package gg.playit.https;

import javax.net.ssl.ExtendedSSLSession;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.X509ExtendedKeyManager;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/** Obtains, stores and renews Let's Encrypt certificates, and answers the HTTP-01 challenges for them. */
public class CertificateManager {
    public static final String CHALLENGE_PREFIX = "/.well-known/acme-challenge/";

    private static final Logger log = Logger.getLogger(CertificateManager.class.getName());
    private static final String LETS_ENCRYPT = "https://acme-v02.api.letsencrypt.org/directory";
    private static final long[] RETRY_MINUTES = {1, 5, 15, 60, 180};
    private static final long RATE_LIMIT_MINUTES = 180;

    private final Path dir;
    private final String directoryUrl;
    private final SSLContext sslContext;
    private final Map<String, Certificate> certificates = new ConcurrentHashMap<>();
    private final Map<String, String> challenges = new ConcurrentHashMap<>();
    private final Map<String, Retry> retries = new ConcurrentHashMap<>();
    private final Set<String> loaded = ConcurrentHashMap.newKeySet();
    private volatile Thread worker;
    private volatile boolean closed;

    private record Certificate(PrivateKey key, X509Certificate[] chain) {
        long expiresAt() {
            return chain[0].getNotAfter().getTime();
        }

        boolean valid() {
            return System.currentTimeMillis() < expiresAt();
        }

        boolean needsRenewal() {
            long lifetime = expiresAt() - chain[0].getNotBefore().getTime();
            return expiresAt() - lifetime / 3 < System.currentTimeMillis();
        }
    }

    private record Retry(int failures, long nextAttempt) {
    }

    public CertificateManager(File dataFolder) throws GeneralSecurityException {
        this.dir = dataFolder.toPath().resolve("certificates");
        this.directoryUrl = System.getProperty("playit.acme.directory", LETS_ENCRYPT);

        sslContext = SSLContext.getInstance("TLS");
        sslContext.init(new KeyManager[]{new DomainKeyManager()}, null, null);
    }

    public boolean hasCertificate(String domain) {
        var certificate = domain == null ? null : certificates.get(domain);
        return certificate != null && certificate.valid();
    }

    public String challengeResponse(String token) {
        return challenges.get(token);
    }

    public SSLEngine newEngine() {
        var engine = sslContext.createSSLEngine();
        engine.setUseClientMode(false);
        engine.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        return engine;
    }

    /** Makes certificates from earlier runs available. */
    public void loadStored(List<String> domains) {
        for (var domain : domains) {
            if (loaded.add(domain)) {
                load(domain);
            }
        }
    }

    /** Requests or renews the certificates for these domains. Returns right away. */
    public synchronized void update(List<String> domains) {
        if (closed || worker != null && worker.isAlive()) {
            return;
        }

        var now = System.currentTimeMillis();
        var pending = domains.stream().filter(domain -> {
            var certificate = certificates.get(domain);
            var retry = retries.get(domain);
            return (certificate == null || certificate.needsRenewal()) && (retry == null || retry.nextAttempt <= now);
        }).toList();

        if (!pending.isEmpty()) {
            worker = new Thread(() -> pending.forEach(this::prepare), "playit-certificates");
            worker.setDaemon(true);
            worker.start();
        }
    }

    public synchronized void close() {
        closed = true;
        if (worker != null) {
            worker.interrupt();
        }
    }

    private void prepare(String domain) {
        if (closed) {
            return;
        }

        try {
            var current = certificates.get(domain);
            if (current != null && !current.needsRenewal()) {
                return;
            }

            log.info("requesting certificate for " + domain);
            issue(domain);
            retries.remove(domain);
            log.info("got certificate for " + domain);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (closed) {
                return;
            }

            var previous = retries.get(domain);
            int failures = previous == null ? 1 : previous.failures + 1;
            long minutes = RETRY_MINUTES[Math.min(failures, RETRY_MINUTES.length) - 1];

            if (e instanceof AcmeClient.AcmeException acme) {
                if (acme.type.equals("rateLimited")) {
                    minutes = RATE_LIMIT_MINUTES;
                } else if (acme.type.equals("accountDoesNotExist") || acme.type.equals("unauthorized") && acme.getMessage().toLowerCase().contains("account")) {
                    try {
                        Files.deleteIfExists(dir.resolve("account.key"));
                    } catch (IOException ignore) {
                    }
                }
            }

            retries.put(domain, new Retry(failures, System.currentTimeMillis() + minutes * 60_000));
            log.warning("failed to get certificate for " + domain + ", next attempt in " + minutes + " minutes: " + e.getMessage());
        }
    }

    private void issue(String domain) throws IOException, InterruptedException, GeneralSecurityException {
        checkReachable(domain);

        var accountKey = loadOrCreateAccountKey();
        var key = generateKey();
        var acme = new AcmeClient(directoryUrl, accountKey);
        var tokens = ConcurrentHashMap.<String>newKeySet();

        String chain;
        try {
            chain = acme.issue(domain, CertificateRequest.create(domain, key), (token, response) -> {
                tokens.add(token);
                challenges.put(token, response);
            });
        } finally {
            challenges.keySet().removeAll(tokens);
        }

        certificates.put(domain, new Certificate(key.getPrivate(), parseChain(chain)));
        write(domain + ".pem", chain + pem("PRIVATE KEY", key.getPrivate().getEncoded()));
    }

    /** A validation that Let's Encrypt cannot reach counts against its rate limits, so reachability is checked first. */
    private void checkReachable(String domain) throws IOException, InterruptedException {
        var random = new SecureRandom();
        var token = "playit-" + Long.toHexString(random.nextLong());
        var expected = Long.toHexString(random.nextLong());
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        var request = HttpRequest.newBuilder(URI.create("http://" + domain + CHALLENGE_PREFIX + token)).timeout(Duration.ofSeconds(10)).build();

        challenges.put(token, expected);
        try {
            String error = "";
            for (int i = 0; i < 12; i++) {
                if (i != 0) {
                    Thread.sleep(5_000);
                }
                try {
                    /* the body is not trusted, so it is only read when it has the expected size */
                    var response = http.send(request, info -> info.statusCode() == 200
                            && info.headers().firstValueAsLong("Content-Length").orElse(-1) == expected.length()
                            ? HttpResponse.BodySubscribers.ofString(StandardCharsets.US_ASCII)
                            : HttpResponse.BodySubscribers.replacing(""));
                    if (expected.equals(response.body())) {
                        return;
                    }
                    error = "unexpected response, HTTP " + response.statusCode();
                } catch (IOException e) {
                    error = e.toString();
                }
            }
            throw new IOException("http://" + domain + " does not reach this server (" + error + ")");
        } finally {
            challenges.remove(token);
        }
    }

    private void load(String domain) {
        try {
            var pem = Files.readString(dir.resolve(domain + ".pem"));
            int keyStart = pem.indexOf("-----BEGIN PRIVATE KEY-----");
            var key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(decodePem(pem.substring(keyStart))));
            var certificate = new Certificate(key, parseChain(pem.substring(0, keyStart)));
            if (certificate.valid()) {
                certificates.put(domain, certificate);
                log.info("loaded certificate for " + domain);
            }
        } catch (NoSuchFileException ignore) {
        } catch (Exception e) {
            log.warning("stored certificate for " + domain + " is not usable: " + e);
        }
    }

    private KeyPair loadOrCreateAccountKey() throws IOException, GeneralSecurityException {
        try {
            var lines = Files.readString(dir.resolve("account.key")).split("\n");
            var factory = KeyFactory.getInstance("EC");
            return new KeyPair(
                    factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(lines[0].trim()))),
                    factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(lines[1].trim())))
            );
        } catch (NoSuchFileException ignore) {
        } catch (RuntimeException | GeneralSecurityException e) {
            log.warning("certificate account key is not usable, creating a new one: " + e);
        }

        var key = generateKey();
        var encoder = Base64.getEncoder();
        write("account.key", encoder.encodeToString(key.getPublic().getEncoded()) + "\n" + encoder.encodeToString(key.getPrivate().getEncoded()) + "\n");
        return key;
    }

    private static KeyPair generateKey() throws GeneralSecurityException {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private void write(String name, String content) throws IOException {
        Files.createDirectories(dir);
        Path temp;
        try {
            temp = Files.createTempFile(dir, "write", ".tmp", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } catch (UnsupportedOperationException e) {
            temp = Files.createTempFile(dir, "write", ".tmp");
        }
        Files.writeString(temp, content);
        Files.move(temp, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }

    private static X509Certificate[] parseChain(String pem) throws GeneralSecurityException {
        return CertificateFactory.getInstance("X.509")
                .generateCertificates(new ByteArrayInputStream(pem.getBytes(StandardCharsets.US_ASCII)))
                .toArray(X509Certificate[]::new);
    }

    private static String pem(String type, byte[] content) {
        return "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(content)
                + "\n-----END " + type + "-----\n";
    }

    private static byte[] decodePem(String pem) {
        return Base64.getMimeDecoder().decode(pem.replaceAll("-----[A-Z ]+-----", ""));
    }

    /** Picks the certificate that matches the domain the TLS client asked for. */
    private class DomainKeyManager extends X509ExtendedKeyManager {
        @Override
        public String chooseEngineServerAlias(String keyType, Principal[] issuers, SSLEngine engine) {
            if (!keyType.equals("EC") || !(engine.getHandshakeSession() instanceof ExtendedSSLSession session)) {
                return null;
            }
            for (var name : session.getRequestedServerNames()) {
                if (name instanceof SNIHostName host && hasCertificate(host.getAsciiName().toLowerCase())) {
                    return host.getAsciiName().toLowerCase();
                }
            }
            return null;
        }

        @Override
        public X509Certificate[] getCertificateChain(String alias) {
            var certificate = certificates.get(alias);
            return certificate == null ? null : certificate.chain;
        }

        @Override
        public PrivateKey getPrivateKey(String alias) {
            var certificate = certificates.get(alias);
            return certificate == null ? null : certificate.key;
        }

        @Override
        public String[] getServerAliases(String keyType, Principal[] issuers) {
            return null;
        }

        @Override
        public String[] getClientAliases(String keyType, Principal[] issuers) {
            return null;
        }

        @Override
        public String chooseClientAlias(String[] keyType, Principal[] issuers, Socket socket) {
            return null;
        }

        @Override
        public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
            return null;
        }
    }
}
