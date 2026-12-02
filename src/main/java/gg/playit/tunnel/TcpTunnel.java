package gg.playit.tunnel;

import gg.playit.https.CertificateManager;
import gg.playit.https.HttpRequestRewriter;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.ssl.SslHandler;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.handler.timeout.IdleStateHandler;

import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * Forwards connections of TCP and HTTPS tunnels to a local server. On an HTTPS tunnel's HTTPS port TLS is terminated
 * here. On its HTTP port, requests are redirected to HTTPS once there is a certificate.
 */
public class TcpTunnel {
    private static final Logger log = Logger.getLogger(TcpTunnel.class.getName());
    private static final int MAX_CONNECTIONS = 512;
    private static final int MAX_HEAD_SIZE = 8192;
    private static final int CLAIM_RESPONSE_SIZE = 8;

    private static final long WARNING_INTERVAL_MS = 60_000;

    private static final AtomicInteger connections = new AtomicInteger();
    private static final AtomicLong lastWarning = new AtomicLong();

    private final EventLoopGroup group;
    private final CertificateManager certificates;
    private final TunnelRoute route;
    private final InetSocketAddress client;
    private final InetSocketAddress tunnelAddress;
    private final boolean http;
    private final boolean tls;

    /** Port offset 0 is an HTTPS tunnel's HTTP port and 1 its HTTPS port. */
    public TcpTunnel(EventLoopGroup group, CertificateManager certificates, TunnelRoute route, InetSocketAddress client,
                     InetSocketAddress tunnelAddress, int portOffset) {
        this.group = group;
        this.certificates = certificates;
        this.route = route;
        this.client = client;
        this.tunnelAddress = tunnelAddress;
        this.http = route.type() == TunnelRoute.Type.HTTPS;
        this.tls = http && portOffset == 1;
    }

    public void start(InetSocketAddress claimAddress, byte[] claimToken, Runnable onClose) {
        boolean refused = tls && route.domains().stream().noneMatch(certificates::hasCertificate);
        if (refused || MAX_CONNECTIONS <= connections.get()) {
            onClose.run();
            return;
        }

        connections.incrementAndGet();

        new Bootstrap()
                .group(group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 8_000)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel channel) {
                        channel.pipeline().addLast("idle", new IdleStateHandler(0, 0, 90, TimeUnit.SECONDS));
                        channel.pipeline().addLast("claim", new ClaimHandler(claimToken));
                    }
                })
                .connect(claimAddress)
                .addListener((ChannelFutureListener) connected -> connected.channel().closeFuture().addListener(closed -> {
                    connections.decrementAndGet();
                    onClose.run();
                }));
    }

    private void warnConnectFailed(Throwable cause) {
        long now = System.currentTimeMillis();
        long last = lastWarning.get();
        if (WARNING_INTERVAL_MS <= now - last && lastWarning.compareAndSet(last, now)) {
            log.warning("failed to connect to local server at " + route.target() + ": " + cause.getMessage());
        }
    }

    /** Sends the claim token and drops the tunnel server's response. The client's data starts after it. */
    private class ClaimHandler extends ChannelInboundHandlerAdapter {
        private final byte[] claimToken;
        private int remaining = CLAIM_RESPONSE_SIZE;

        private ClaimHandler(byte[] claimToken) {
            this.claimToken = claimToken;
        }

        @Override
        public void channelActive(ChannelHandlerContext ctx) {
            ctx.writeAndFlush(Unpooled.wrappedBuffer(claimToken));
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            var data = (ByteBuf) msg;
            int skip = Math.min(remaining, data.readableBytes());
            data.skipBytes(skip);
            remaining -= skip;
            if (remaining != 0) {
                data.release();
                return;
            }

            var pipeline = ctx.pipeline();
            if (tls) {
                pipeline.addLast(new SslHandler(certificates.newEngine()));
                pipeline.addLast(new ProxyHandler());
            } else {
                pipeline.addLast(http ? new HttpHeadHandler() : new ProxyHandler());
            }
            ctx.fireChannelRead(data);
            pipeline.remove(this);
        }

        @Override
        public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
            if (event instanceof IdleStateEvent) {
                ctx.close();
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }

    /** Reads the first request's head to answer ACME challenges and redirect to HTTPS. */
    private class HttpHeadHandler extends ChannelInboundHandlerAdapter {
        private ByteBuf head = Unpooled.buffer(512);

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            var data = (ByteBuf) msg;
            if (head == null) {
                data.release();
                return;
            }
            head.writeBytes(data);
            data.release();

            var text = head.toString(StandardCharsets.ISO_8859_1);
            if (!text.contains("\r\n\r\n")) {
                if (MAX_HEAD_SIZE < head.readableBytes()) {
                    ctx.close();
                }
                return;
            }

            var request = text.substring(0, text.indexOf("\r\n")).split(" ");
            if (request.length != 3 || !request[1].startsWith("/")) {
                respond(ctx, "400 Bad Request", "", "bad request");
                return;
            }
            var path = request[1];

            if (path.startsWith(CertificateManager.CHALLENGE_PREFIX)) {
                var response = certificates.challengeResponse(path.substring(CertificateManager.CHALLENGE_PREFIX.length()));
                respond(ctx, response == null ? "404 Not Found" : "200 OK", "", response == null ? "not found" : response);
                return;
            }

            var secureDomain = requestedDomain(text);
            if (certificates.hasCertificate(secureDomain)) {
                respond(ctx, "308 Permanent Redirect", "Location: https://" + secureDomain + path + "\r\n", "");
                return;
            }

            var buffered = head;
            head = null;
            ctx.pipeline().addLast(new ProxyHandler());
            ctx.fireChannelRead(buffered);
            ctx.pipeline().remove(this);
        }

        private String requestedDomain(String text) {
            for (var line : text.split("\r\n")) {
                if (line.regionMatches(true, 0, "host:", 0, 5)) {
                    var host = line.substring(5).trim().toLowerCase().replaceAll(":\\d+$", "");
                    return route.domains().contains(host) ? host : null;
                }
            }
            return null;
        }

        private void respond(ChannelHandlerContext ctx, String status, String headers, String body) {
            releaseHead();
            var response = "HTTP/1.1 " + status + "\r\n" + headers
                    + "Content-Type: text/plain\r\nContent-Length: " + body.length() + "\r\nConnection: close\r\n\r\n" + body;
            ctx.writeAndFlush(Unpooled.copiedBuffer(response, StandardCharsets.ISO_8859_1)).addListener(ChannelFutureListener.CLOSE);
        }

        private void releaseHead() {
            if (head != null) {
                head.release();
                head = null;
            }
        }

        @Override
        public void handlerRemoved(ChannelHandlerContext ctx) {
            releaseHead();
        }

        @Override
        public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
            if (event instanceof IdleStateEvent) {
                ctx.close();
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }

    /** Connects to the local server and relays in both directions, reading only as fast as the other side accepts. */
    private class ProxyHandler extends ChannelInboundHandlerAdapter {
        private final HttpRequestRewriter rewriter = !http ? null : new HttpRequestRewriter(client.getAddress(), tls ? "https" : "http");
        private Channel local;
        private ByteBuf early;

        @Override
        public void handlerAdded(ChannelHandlerContext ctx) {
            ctx.channel().config().setAutoRead(false);
            boolean sendHeader = route.proxyProtocol() && route.target().getAddress() instanceof Inet4Address
                    && route.target().getAddress().isLoopbackAddress();
            if (sendHeader) {
                connect(ctx, new InetSocketAddress(ProxyProtocol.SOURCE, 0), true);
            } else {
                connect(ctx, route.trustsLoopback() ? null : LocalAddress.bindFor(client.getAddress(), route.target()), false);
            }
        }

        private void connect(ChannelHandlerContext ctx, InetSocketAddress bind, boolean sendHeader) {
            new Bootstrap()
                    .group(ctx.channel().eventLoop())
                    .channel(NioSocketChannel.class)
                    .option(ChannelOption.TCP_NODELAY, true)
                    .option(ChannelOption.AUTO_READ, false)
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                    .handler(new RelayHandler(ctx.channel()))
                    .connect(route.target(), bind)
                    .addListener((ChannelFutureListener) future -> {
                        if (!future.isSuccess()) {
                            /* not every OS allows binding to all of 127.0.0.0/8 */
                            if (bind != null) {
                                connect(ctx, null, false);
                                return;
                            }
                            warnConnectFailed(future.cause());
                            ctx.close();
                            return;
                        }

                        local = future.channel();
                        if (!ctx.channel().isActive()) {
                            local.close();
                            return;
                        }
                        if (sendHeader) {
                            local.writeAndFlush(Unpooled.wrappedBuffer(ProxyProtocol.tcpHeader(client, tunnelAddress)));
                        }
                        local.read();
                        if (early != null) {
                            local.writeAndFlush(early);
                            early = null;
                        }
                        /* the TLS handshake also needs these reads */
                        ctx.channel().config().setAutoRead(true);
                    });
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            var data = rewriter == null ? (ByteBuf) msg : rewrite(ctx, (ByteBuf) msg);
            if (data == null) {
                ctx.close();
                return;
            }
            if (!data.isReadable()) {
                data.release();
                return;
            }

            if (local == null) {
                early = early == null ? data : Unpooled.wrappedBuffer(early, data);
                return;
            }

            local.writeAndFlush(data);
            if (!local.isWritable()) {
                ctx.channel().config().setAutoRead(false);
            }
        }

        /** Returns null when the request must not be forwarded. */
        private ByteBuf rewrite(ChannelHandlerContext ctx, ByteBuf received) {
            var data = ctx.alloc().buffer(received.readableBytes() + 256);
            try {
                rewriter.rewrite(received, data);
                return data;
            } catch (HttpRequestRewriter.BadRequest e) {
                data.release();
                return null;
            } finally {
                received.release();
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            if (local != null) {
                local.writeAndFlush(Unpooled.EMPTY_BUFFER).addListener(ChannelFutureListener.CLOSE);
            }
        }

        @Override
        public void handlerRemoved(ChannelHandlerContext ctx) {
            if (early != null) {
                early.release();
                early = null;
            }
        }

        @Override
        public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
            if (event instanceof IdleStateEvent) {
                ctx.close();
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }

    /** The local server's side of a relayed connection. */
    private static class RelayHandler extends ChannelInboundHandlerAdapter {
        private final Channel tunnel;

        private RelayHandler(Channel tunnel) {
            this.tunnel = tunnel;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            tunnel.writeAndFlush(msg).addListener(future -> {
                if (future.isSuccess()) {
                    ctx.read();
                } else {
                    ctx.close();
                }
            });
        }

        @Override
        public void channelWritabilityChanged(ChannelHandlerContext ctx) {
            if (ctx.channel().isWritable()) {
                tunnel.config().setAutoRead(true);
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            tunnel.writeAndFlush(Unpooled.EMPTY_BUFFER).addListener(ChannelFutureListener.CLOSE);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }
}
