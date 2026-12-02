package gg.playit.https;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

/** A minimal ACME (RFC 8555) client that validates domains with HTTP-01 challenges. */
public class AcmeClient {
    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final KeyPair accountKey;
    private final JsonNode directory;
    private String accountUrl;
    private String nonce;

    public interface Challenges {
        void add(String token, String response);
    }

    public static class AcmeException extends IOException {
        public final String type;

        AcmeException(String type, String message) {
            super(message);
            this.type = type;
        }
    }

    public AcmeClient(String directoryUrl, KeyPair accountKey) throws IOException, InterruptedException, GeneralSecurityException {
        this.accountKey = accountKey;

        var response = http.send(get(directoryUrl), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("ACME directory returned HTTP " + response.statusCode());
        }
        directory = JSON.readTree(response.body());

        /* returns the existing account when the key is already registered */
        var account = post(directory.path("newAccount").asText(), Map.of("termsOfServiceAgreed", true));
        accountUrl = location(account);
    }

    /** Returns the PEM certificate chain for the request. */
    public String issue(String domain, byte[] certificateRequest, Challenges challenges)
            throws IOException, InterruptedException, GeneralSecurityException {
        var created = post(directory.path("newOrder").asText(), Map.of(
                "identifiers", new Object[]{Map.of("type", "dns", "value", domain)}
        ));
        var orderUrl = location(created);
        var order = JSON.readTree(created.body());

        for (var authorizationUrl : order.path("authorizations")) {
            authorize(authorizationUrl.asText(), challenges);
        }

        order = waitFor(orderUrl, "pending");
        if (order.path("status").asText().equals("ready")) {
            post(order.path("finalize").asText(), Map.of("csr", BASE64.encodeToString(certificateRequest)));
            order = waitFor(orderUrl, "processing", "ready");
        }
        if (!order.path("status").asText().equals("valid")) {
            throw new IOException("certificate order is " + order.path("status").asText());
        }

        return post(order.path("certificate").asText(), null).body();
    }

    private void authorize(String url, Challenges challenges) throws IOException, InterruptedException, GeneralSecurityException {
        var authorization = JSON.readTree(post(url, null).body());
        if (authorization.path("status").asText().equals("valid")) {
            return;
        }

        for (var challenge : authorization.path("challenges")) {
            if (!challenge.path("type").asText().equals("http-01")) {
                continue;
            }

            var token = challenge.path("token").asText();
            var thumbprint = MessageDigest.getInstance("SHA-256").digest(jwk().getBytes(StandardCharsets.UTF_8));
            challenges.add(token, token + "." + BASE64.encodeToString(thumbprint));
            post(challenge.path("url").asText(), Map.of());

            authorization = waitFor(url, "pending");
            if (!authorization.path("status").asText().equals("valid")) {
                var detail = "";
                for (var result : authorization.path("challenges")) {
                    detail += result.path("error").path("detail").asText();
                }
                throw new IOException("validation failed: " + detail);
            }
            return;
        }

        throw new IOException("no HTTP challenge was offered");
    }

    private JsonNode waitFor(String url, String... pendingStates) throws IOException, InterruptedException, GeneralSecurityException {
        for (int i = 0; i < 60; i++) {
            var body = JSON.readTree(post(url, null).body());
            var status = body.path("status").asText();
            if (Arrays.stream(pendingStates).noneMatch(status::equals)) {
                return body;
            }
            Thread.sleep(2_000);
        }
        throw new IOException("timed out waiting for the certificate authority");
    }

    /** Sends a signed request. A null payload makes it a POST-as-GET. */
    private HttpResponse<String> post(String url, Object payload) throws IOException, InterruptedException, GeneralSecurityException {
        for (int attempt = 0; ; attempt++) {
            if (nonce == null) {
                var request = HttpRequest.newBuilder(URI.create(directory.path("newNonce").asText()))
                        .timeout(Duration.ofSeconds(30))
                        .method("HEAD", HttpRequest.BodyPublishers.noBody())
                        .build();
                nonce = http.send(request, HttpResponse.BodyHandlers.discarding()).headers().firstValue("Replay-Nonce")
                        .orElseThrow(() -> new IOException("certificate authority sent no nonce"));
            }

            var key = accountUrl == null ? "\"jwk\":" + jwk() : "\"kid\":" + JSON.writeValueAsString(accountUrl);
            var header = "{\"alg\":\"ES256\"," + key
                    + ",\"nonce\":" + JSON.writeValueAsString(nonce)
                    + ",\"url\":" + JSON.writeValueAsString(url) + "}";
            nonce = null;

            var encodedHeader = BASE64.encodeToString(header.getBytes(StandardCharsets.UTF_8));
            var encodedPayload = payload == null ? "" : BASE64.encodeToString(JSON.writeValueAsBytes(payload));

            var signer = Signature.getInstance("SHA256withECDSAinP1363Format");
            signer.initSign(accountKey.getPrivate());
            signer.update((encodedHeader + "." + encodedPayload).getBytes(StandardCharsets.US_ASCII));

            var body = JSON.writeValueAsString(Map.of(
                    "protected", encodedHeader,
                    "payload", encodedPayload,
                    "signature", BASE64.encodeToString(signer.sign())
            ));

            var request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/jose+json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            nonce = response.headers().firstValue("Replay-Nonce").orElse(null);

            if (response.statusCode() / 100 == 2) {
                return response;
            }

            String type = "";
            String detail = "HTTP " + response.statusCode();
            try {
                var problem = JSON.readTree(response.body());
                type = problem.path("type").asText().replace("urn:ietf:params:acme:error:", "");
                detail = problem.path("detail").asText(detail);
            } catch (IOException ignore) {
            }

            if (type.equals("badNonce") && attempt < 3) {
                continue;
            }
            throw new AcmeException(type, detail);
        }
    }

    private static HttpRequest get(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).build();
    }

    private static String location(HttpResponse<?> response) throws IOException {
        return response.headers().firstValue("Location").orElseThrow(() -> new IOException("certificate authority sent no Location header"));
    }

    /** The account key with its members in the order that RFC 7638 thumbprints require. */
    private String jwk() {
        var point = ((ECPublicKey) accountKey.getPublic()).getW();
        return "{\"crv\":\"P-256\",\"kty\":\"EC\",\"x\":\"" + coordinate(point.getAffineX())
                + "\",\"y\":\"" + coordinate(point.getAffineY()) + "\"}";
    }

    private static String coordinate(BigInteger value) {
        var bytes = value.toByteArray();
        var out = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, out, 32 - length, length);
        return BASE64.encodeToString(out);
    }
}
