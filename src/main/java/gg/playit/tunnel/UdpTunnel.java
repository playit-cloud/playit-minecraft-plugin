package gg.playit.tunnel;

import gg.playit.messages.ControlFeedReader;
import gg.playit.messages.UdpFlow;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.nio.NioDatagramChannel;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.LongFunction;
import java.util.logging.Logger;

/**
 * Carries UDP between the tunnel server and local services. Each remote client gets its own local socket.
 * Everything except the public methods runs on a single event loop, so the state needs no locks.
 */
public class UdpTunnel {
    private static final Logger log = Logger.getLogger(UdpTunnel.class.getName());

    private static final int MAX_CLIENTS = 2048;
    private static final double NEW_CLIENTS_PER_SECOND = 16;
    private static final double NEW_CLIENTS_BURST = 32;
    private static final long CLIENT_TIMEOUT_MS = 90_000;
    private static final long ESTABLISH_INTERVAL_MS = 10_000;

    private final EventLoop loop;
    private final LongFunction<TunnelRoute> routes;

    private final Map<ClientKey, Client> clients = new HashMap<>();
    private final Future<?> maintenance;
    private Channel channel;
    private InetSocketAddress tunnelAddress;
    private byte[] token;
    private boolean opening;
    private boolean closed;
    private long lastEstablishSent;
    private double newClientTokens = NEW_CLIENTS_BURST;
    private long newClientTokensAt = System.currentTimeMillis();
    private volatile long lastEstablished;

    public UdpTunnel(EventLoopGroup group, LongFunction<TunnelRoute> routes) {
        this.loop = group.next();
        this.routes = routes;
        this.maintenance = loop.scheduleWithFixedDelay(this::maintain, 1, 1, TimeUnit.SECONDS);
    }

    /** True when the tunnel server should be asked for new channel details. */
    public boolean needsDetails() {
        return 15_000 < System.currentTimeMillis() - lastEstablished;
    }

    public void update(ControlFeedReader.UdpChannelDetails details) {
        loop.execute(() -> {
            try {
                tunnelAddress = details.tunnelAddr.toAddress();
            } catch (Exception e) {
                log.warning("got invalid UDP channel address: " + e);
                return;
            }
            token = details.token;

            if (channel != null) {
                sendEstablish();
            } else if (!opening && !closed) {
                open();
            }
        });
    }

    public void close() {
        loop.execute(() -> {
            closed = true;
            maintenance.cancel(false);
            if (channel != null) {
                channel.close();
            }
            clients.values().forEach(Client::close);
            clients.clear();
        });
    }

    private void open() {
        opening = true;
        new Bootstrap()
                .group(loop)
                .channel(NioDatagramChannel.class)
                .handler(new SimpleChannelInboundHandler<DatagramPacket>() {
                    @Override
                    protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) {
                        if (packet.sender().equals(tunnelAddress)) {
                            handleTunnelPacket(packet.content());
                        }
                    }

                    @Override
                    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
                        log.fine("UDP channel error: " + cause);
                    }
                })
                .bind(0)
                .addListener((ChannelFutureListener) future -> {
                    opening = false;
                    if (!future.isSuccess()) {
                        log.warning("failed to open UDP channel: " + future.cause());
                        return;
                    }
                    channel = future.channel();
                    if (closed) {
                        channel.close();
                        return;
                    }
                    sendEstablish();
                });
    }

    private void sendEstablish() {
        lastEstablishSent = System.currentTimeMillis();
        channel.writeAndFlush(new DatagramPacket(Unpooled.copiedBuffer(token), tunnelAddress));
    }

    private void maintain() {
        if (closed || channel == null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (ESTABLISH_INTERVAL_MS <= now - lastEstablishSent) {
            sendEstablish();
        }

        var expired = new ArrayList<Client>();
        for (var client : clients.values()) {
            var route = routes.apply(client.key.tunnelId);
            boolean current = route != null && route.type() == TunnelRoute.Type.UDP && route.target().equals(client.target)
                    && (client.endpoint != null || route.endpoint() == null || !route.endpoint().isRunning());
            if (!current || CLIENT_TIMEOUT_MS < now - client.lastFromTunnel || CLIENT_TIMEOUT_MS < now - client.lastFromLocal) {
                expired.add(client);
            }
        }
        for (var client : expired) {
            clients.remove(client.key);
            client.close();
        }
    }

    private void handleTunnelPacket(ByteBuf content) {
        var buffer = content.nioBuffer();
        if (UdpFlow.isEstablished(buffer)) {
            if (lastEstablished == 0) {
                log.info("UDP channel established");
            }
            lastEstablished = System.currentTimeMillis();
            return;
        }

        var flow = UdpFlow.fromTail(buffer);
        if (flow == null) {
            return;
        }

        var key = new ClientKey(flow.src(), flow.dst(), flow.tunnelId());
        var client = clients.get(key);
        if (client != null && client.endpoint != null) {
            client.lastFromTunnel = System.currentTimeMillis();
            client.flow = flow;
            if (client.sendToEndpoint(content.copy(content.readerIndex(), content.readableBytes() - flow.length()))) {
                return;
            }
            clients.remove(key);
            client.close();
            client = null;
        }
        if (client == null) {
            var route = routes.apply(flow.tunnelId());
            if (route == null || route.type() != TunnelRoute.Type.UDP || flow.portOffset() != 0 || !allowNewClient()) {
                return;
            }
            client = new Client(key, route);
            clients.put(key, client);

            if (client.endpoint != null) {
                client.flow = flow;
                if (client.sendToEndpoint(content.copy(content.readerIndex(), content.readableBytes() - flow.length()))) {
                    return;
                }
                client.endpoint = null;
            }
            client.connect(LocalAddress.bindFor(flow.src().getAddress(), route.target()));
        }

        client.flow = flow;
        client.lastFromTunnel = System.currentTimeMillis();
        client.sendToLocal(content.copy(content.readerIndex(), content.readableBytes() - flow.length()));
    }

    private boolean allowNewClient() {
        long now = System.currentTimeMillis();
        newClientTokens = Math.min(NEW_CLIENTS_BURST, newClientTokens + (now - newClientTokensAt) / 1000.0 * NEW_CLIENTS_PER_SECOND);
        newClientTokensAt = now;
        if (newClientTokens < 1 || MAX_CLIENTS <= clients.size()) {
            return false;
        }
        newClientTokens -= 1;
        return true;
    }

    private record ClientKey(InetSocketAddress src, InetSocketAddress dst, long tunnelId) {
    }

    private class Client extends SimpleChannelInboundHandler<DatagramPacket> {
        private final ClientKey key;
        private final InetSocketAddress target;
        private UdpEndpoint endpoint;
        private InetSocketAddress localAddress;
        private UdpFlow flow;
        private Channel local;
        private boolean clientClosed;
        private ByteBuf firstPacket;
        private long lastFromTunnel = System.currentTimeMillis();
        private long lastFromLocal = System.currentTimeMillis();

        private Client(ClientKey key, TunnelRoute route) {
            this.key = key;
            this.target = route.target();
            this.endpoint = route.endpoint();
        }

        private boolean sendToEndpoint(ByteBuf payload) {
            var data = new byte[payload.readableBytes()];
            payload.readBytes(data);
            payload.release();
            return endpoint.receive(key.src, data, reply -> loop.execute(() -> {
                lastFromLocal = System.currentTimeMillis();
                sendToTunnel(Unpooled.wrappedBuffer(reply));
            }));
        }

        private void sendToTunnel(ByteBuf payload) {
            if (channel != null && flow != null && !clientClosed) {
                var out = Unpooled.wrappedBuffer(payload, Unpooled.wrappedBuffer(flow.replyFooter()));
                channel.writeAndFlush(new DatagramPacket(out, tunnelAddress));
            } else {
                payload.release();
            }
        }

        private void connect(InetSocketAddress bind) {
            new Bootstrap()
                    .group(loop)
                    .channel(NioDatagramChannel.class)
                    .handler(this)
                    .connect(target, bind)
                    .addListener((ChannelFutureListener) future -> {
                        if (!future.isSuccess()) {
                            /* not every OS allows binding to all of 127.0.0.0/8 */
                            if (bind != null && !clientClosed) {
                                connect(null);
                                return;
                            }
                            log.warning("failed to open local UDP socket for " + target + ": " + future.cause());
                            clients.remove(key, this);
                            close();
                            return;
                        }

                        local = future.channel();
                        if (clientClosed) {
                            local.close();
                            return;
                        }
                        localAddress = (InetSocketAddress) local.localAddress();
                        TrueAddresses.add(localAddress, key.src);
                        if (firstPacket != null) {
                            local.writeAndFlush(firstPacket);
                            firstPacket = null;
                        }
                    });
        }

        private void sendToLocal(ByteBuf payload) {
            if (local != null) {
                local.writeAndFlush(payload);
            } else if (firstPacket == null && !clientClosed) {
                firstPacket = payload;
            } else {
                payload.release();
            }
        }

        private void close() {
            clientClosed = true;
            if (localAddress != null) {
                TrueAddresses.remove(localAddress, key.src);
            }
            if (local != null) {
                local.close();
            }
            if (firstPacket != null) {
                firstPacket.release();
                firstPacket = null;
            }
        }

        @Override
        public boolean isSharable() {
            /* a failed connect is retried with the same handler */
            return true;
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) {
            lastFromLocal = System.currentTimeMillis();
            sendToTunnel(packet.content().retain());
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            /* the local server is not listening yet, the client is kept so it recovers */
            log.fine("local UDP error for " + target + ": " + cause);
        }
    }
}
