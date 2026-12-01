package gg.playit.https;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CertificateRequestTest {
    @Test
    void opensslAcceptsTheRequest(@TempDir Path dir) throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        var request = CertificateRequest.create("map.example.com", generator.generateKeyPair());

        var file = dir.resolve("request.pem");
        Files.writeString(file, "-----BEGIN CERTIFICATE REQUEST-----\n" + Base64.getMimeEncoder().encodeToString(request) + "\n-----END CERTIFICATE REQUEST-----\n");

        Process openssl;
        try {
            openssl = new ProcessBuilder("openssl", "req", "-in", file.toString(), "-noout", "-verify", "-text").redirectErrorStream(true).start();
        } catch (java.io.IOException e) {
            assumeTrue(false, "openssl is not installed");
            return;
        }
        var output = new String(openssl.getInputStream().readAllBytes());
        assertEquals(0, openssl.waitFor(), output);
        assertTrue(output.contains("verify OK"), output);
        assertTrue(output.contains("DNS:map.example.com"), output);
    }
}
