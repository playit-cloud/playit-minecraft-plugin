package gg.playit.https;

import io.netty.buffer.ByteBuf;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Set;

/**
 * Follows the requests on one HTTP/1.1 connection and replaces the headers that name the client, so local servers
 * see the real address and clients cannot claim another one. Anything whose end cannot be told for certain is
 * refused, since a request hidden in another one's body would keep its own headers.
 */
public class HttpRequestRewriter {
    private static final int MAX_HEAD = 64 * 1024;
    private static final int MAX_LINE = 4096;
    private static final Set<String> CLIENT_HEADERS = Set.of(
            "x-forwarded-for", "x-forwarded-proto", "x-forwarded-host", "x-forwarded-port", "x-forwarded-server",
            "x-real-ip", "x-client-ip", "client-ip", "true-client-ip", "cf-connecting-ip", "forwarded", "via",
            /* what follows a protocol switch could not be checked, and none of the supported servers need one */
            "upgrade"
    );

    private enum State { HEAD, BODY, CHUNK_SIZE, CHUNK_DATA, CHUNK_END, TRAILER }

    public static class BadRequest extends Exception {
        BadRequest(String message) {
            super(message);
        }
    }

    private final String clientAddress;
    private final String scheme;
    private final StringBuilder line = new StringBuilder();
    private final ArrayList<String> head = new ArrayList<>();
    private State state = State.HEAD;
    private int headSize;
    private long remaining;

    public HttpRequestRewriter(InetAddress client, String scheme) {
        var address = client.getHostAddress();
        int scope = address.indexOf('%');
        this.clientAddress = scope < 0 ? address : address.substring(0, scope);
        this.scheme = scheme;
    }

    /** Moves everything readable from in to out. After an exception the connection must be closed. */
    public void rewrite(ByteBuf in, ByteBuf out) throws BadRequest {
        while (in.isReadable()) {
            switch (state) {
                case BODY -> {
                    int length = (int) Math.min(remaining, in.readableBytes());
                    out.writeBytes(in, length);
                    remaining -= length;
                    if (remaining == 0) {
                        state = State.HEAD;
                    }
                }
                case CHUNK_DATA -> {
                    int length = (int) Math.min(remaining, in.readableBytes());
                    out.writeBytes(in, length);
                    remaining -= length;
                    if (remaining == 0) {
                        state = State.CHUNK_END;
                    }
                }
                default -> readLine(in, out);
            }
        }
    }

    private void readLine(ByteBuf in, ByteBuf out) throws BadRequest {
        while (in.isReadable()) {
            char c = (char) in.readUnsignedByte();
            if (c != '\n') {
                line.append(c);
                if (MAX_HEAD < ++headSize || state != State.HEAD && MAX_LINE < line.length()) {
                    throw new BadRequest("too long");
                }
                continue;
            }

            int end = line.length() - 1;
            if (end < 0 || line.charAt(end) != '\r') {
                throw new BadRequest("bare line feed");
            }
            var text = line.substring(0, end);
            line.setLength(0);
            if (text.indexOf('\r') >= 0 || text.indexOf('\0') >= 0) {
                throw new BadRequest("control character");
            }

            if (state == State.HEAD) {
                headLine(text, out);
            } else {
                chunkLine(text, out);
            }
            return;
        }
    }

    private void chunkLine(String text, ByteBuf out) throws BadRequest {
        headSize = 0;
        if (state == State.TRAILER) {
            /* trailers are dropped, they could carry the headers that were removed from the head */
            if (text.isEmpty()) {
                write(out, "\r\n");
                state = State.HEAD;
            }
            return;
        }

        if (state == State.CHUNK_END) {
            if (!text.isEmpty()) {
                throw new BadRequest("chunk is longer than its size");
            }
            state = State.CHUNK_SIZE;
            write(out, "\r\n");
            return;
        }

        /* extensions after the size are dropped */
        var size = text.split(";", 2)[0].strip();
        if (!size.matches("[0-9A-Fa-f]{1,15}")) {
            throw new BadRequest("invalid chunk size");
        }
        remaining = Long.parseLong(size, 16);
        write(out, size + "\r\n");
        state = remaining == 0 ? State.TRAILER : State.CHUNK_DATA;
    }

    private void headLine(String text, ByteBuf out) throws BadRequest {
        if (!text.isEmpty()) {
            head.add(text);
            return;
        }
        if (head.isEmpty()) {
            throw new BadRequest("missing request line");
        }

        var request = head.get(0).split(" ", -1);
        if (request.length != 3 || !request[0].matches("[A-Z]{1,20}") || request[1].isEmpty()
                || !(request[2].equals("HTTP/1.1") || request[2].equals("HTTP/1.0")) || request[0].equals("CONNECT")) {
            throw new BadRequest("invalid request line");
        }

        var rewritten = new StringBuilder(head.get(0)).append("\r\n");
        String length = null;
        boolean chunked = false;

        for (var header : head.subList(1, head.size())) {
            int colon = header.indexOf(':');
            /* also refuses folded headers and spaces before the colon, which servers read differently */
            if (colon < 1 || !header.substring(0, colon).matches("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) {
                throw new BadRequest("invalid header");
            }
            /* some servers treat underscores as dashes */
            var name = header.substring(0, colon).toLowerCase().replace('_', '-');
            var value = header.substring(colon + 1).strip();

            if (CLIENT_HEADERS.contains(name)) {
                continue;
            }
            switch (name) {
                case "content-length" -> {
                    if (length != null || !value.matches("[0-9]{1,18}")) {
                        throw new BadRequest("invalid content length");
                    }
                    length = value;
                }
                case "transfer-encoding" -> {
                    if (chunked || !value.equalsIgnoreCase("chunked") || request[2].equals("HTTP/1.0")) {
                        throw new BadRequest("unsupported transfer encoding");
                    }
                    chunked = true;
                }
                case "connection" -> {
                    for (var option : value.split(",")) {
                        /* would make the server ignore the headers added here */
                        if (option.strip().toLowerCase().startsWith("x-forwarded")) {
                            throw new BadRequest("invalid connection option");
                        }
                    }
                }
                default -> {
                }
            }
            rewritten.append(header).append("\r\n");
        }
        if (chunked && length != null) {
            throw new BadRequest("two body lengths");
        }

        rewritten.append("X-Forwarded-For: ").append(clientAddress).append("\r\n");
        rewritten.append("X-Real-IP: ").append(clientAddress).append("\r\n");
        rewritten.append("X-Forwarded-Proto: ").append(scheme).append("\r\n\r\n");
        write(out, rewritten.toString());

        head.clear();
        headSize = 0;
        remaining = length == null ? 0 : Long.parseLong(length);
        state = chunked ? State.CHUNK_SIZE : 0 < remaining ? State.BODY : State.HEAD;
    }

    private static void write(ByteBuf out, String text) {
        out.writeCharSequence(text, StandardCharsets.ISO_8859_1);
    }
}
