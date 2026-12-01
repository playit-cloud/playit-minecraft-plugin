package gg.playit.https;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestRewriterTest {
    private static final String ADDED = "X-Forwarded-For: 1.2.3.4\r\nX-Real-IP: 1.2.3.4\r\nX-Forwarded-Proto: https\r\n\r\n";

    private static HttpRequestRewriter rewriter() throws Exception {
        return new HttpRequestRewriter(InetAddress.getByName("1.2.3.4"), "https");
    }

    private static String rewrite(HttpRequestRewriter rewriter, String input, int step) throws Exception {
        var out = Unpooled.buffer();
        for (int i = 0; i < input.length(); i += step) {
            var part = input.substring(i, Math.min(input.length(), i + step));
            rewriter.rewrite(Unpooled.copiedBuffer(part, StandardCharsets.ISO_8859_1), out);
        }
        return out.toString(StandardCharsets.ISO_8859_1);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 7, 100_000})
    void rewritesEveryRequestOnTheConnection(int step) throws Exception {
        var get = "GET /a HTTP/1.1\r\nHost: x\r\n";
        var post = "POST /b HTTP/1.1\r\nContent-Length: 5\r\n";
        var chunked = "POST /c HTTP/1.1\r\nTransfer-Encoding: chunked\r\n";
        var spoofed = "x-forwarded-for: 9.9.9.9\r\nX_Forwarded_For: 9.9.9.9\r\nForwarded: for=9.9.9.9\r\nX-Real-IP: 9.9.9.9\r\n";
        var input = get + spoofed + "\r\n" + post + "\r\nGET /" + chunked + spoofed
                + "\r\n5;ext=1\r\nhello\r\n1\r\n\n\r\n0\r\nX-Forwarded-For: 9.9.9.9\r\n\r\n" + get + "\r\n";
        var expected = get + ADDED + post + ADDED + "GET /" + chunked + ADDED
                + "5\r\nhello\r\n1\r\n\n\r\n0\r\n\r\n" + get + ADDED;
        assertEquals(expected, rewrite(rewriter(), input, step));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "POST / HTTP/1.1\r\nContent-Length: 1\r\nTransfer-Encoding: chunked\r\n\r\n",
            "POST / HTTP/1.1\r\nContent-Length: 1\r\nContent-Length: 2\r\n\r\n",
            "POST / HTTP/1.1\r\nContent-Length: +1\r\n\r\n",
            "POST / HTTP/1.1\r\nTransfer-Encoding: gzip, chunked\r\n\r\n",
            "POST / HTTP/1.0\r\nTransfer-Encoding: chunked\r\n\r\n",
            "POST / HTTP/1.1\r\nTransfer-Encoding : chunked\r\n\r\n",
            "POST / HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n-1\r\n",
            "POST / HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n1\r\nab\r\n",
            "GET / HTTP/1.1\r\nA: b\r\n folded: c\r\n\r\n",
            "GET / HTTP/1.1\nX-Forwarded-For: 9.9.9.9\n\n",
            "GET / HTTP/1.1\r\nA: b\rX-Forwarded-For: 9.9.9.9\r\n\r\n",
            "GET / HTTP/1.1\r\nConnection: close, X-Forwarded-For\r\n\r\n",
            "CONNECT a:1 HTTP/1.1\r\n\r\n",
            "GET  / HTTP/1.1\r\n\r\n",
            "\r\n",
            "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n"
    })
    void refusesAmbiguousRequests(String request) {
        assertThrows(HttpRequestRewriter.BadRequest.class, () -> rewrite(rewriter(), request, 100_000));
    }

    @Test
    void removesProtocolSwitches() throws Exception {
        assertEquals("GET /ws HTTP/1.1\r\n" + ADDED, rewrite(rewriter(), "GET /ws HTTP/1.1\r\nUpgrade: websocket\r\n\r\n", 3));
    }
}
