package gg.playit.services;

import de.maxhenkel.voicechat.api.RawUdpPacket;
import de.maxhenkel.voicechat.api.VoicechatSocket;
import gg.playit.tunnel.UdpEndpoint;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Adds tunnel traffic to voice chat's own socket, so it sees every player's real address. */
class VoiceChatSocket implements VoicechatSocket, UdpEndpoint {
    private static final int QUEUE_SIZE = 1024;
    private static final long PLAYER_TIMEOUT_MS = 90_000;

    private final VoicechatSocket socket;
    private final BlockingQueue<Received> queue = new LinkedBlockingQueue<>(QUEUE_SIZE);
    private final Map<SocketAddress, TunnelPlayer> tunnelPlayers = new ConcurrentHashMap<>();
    private volatile boolean open;
    private long lastCleanup;

    /** Either a packet or the error that reading one failed with. */
    private record Received(RawUdpPacket packet, Exception error) {
    }

    private record TunnelPlayer(Consumer<byte[]> reply, long lastReceived) {
    }

    private record Packet(byte[] getData, long getTimestamp, SocketAddress getSocketAddress) implements RawUdpPacket {
    }

    VoiceChatSocket(VoicechatSocket socket) {
        this.socket = socket;
    }

    @Override
    public void open(int port, String bindAddress) throws Exception {
        socket.open(port, bindAddress);
        open = true;

        var reader = new Thread(this::readDirect, "playit-voice-chat");
        reader.setDaemon(true);
        reader.start();
    }

    private void readDirect() {
        while (!isClosed()) {
            try {
                Received received;
                try {
                    received = new Received(socket.read(), null);
                    /* an address that is now used directly must not be answered through the tunnel */
                    tunnelPlayers.remove(received.packet.getSocketAddress());
                } catch (Exception e) {
                    received = new Received(null, e);
                }
                queue.put(received);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    @Override
    public boolean isRunning() {
        return !isClosed();
    }

    @Override
    public boolean receive(InetSocketAddress player, byte[] data, Consumer<byte[]> reply) {
        if (isClosed()) {
            return false;
        }

        long now = System.currentTimeMillis();
        tunnelPlayers.put(player, new TunnelPlayer(reply, now));
        if (PLAYER_TIMEOUT_MS < now - lastCleanup) {
            lastCleanup = now;
            tunnelPlayers.values().removeIf(entry -> PLAYER_TIMEOUT_MS < now - entry.lastReceived);
        }

        queue.offer(new Received(new Packet(data, now, player), null));
        return true;
    }

    @Override
    public RawUdpPacket read() throws Exception {
        while (!isClosed()) {
            var received = queue.poll(100, TimeUnit.MILLISECONDS);
            if (received == null) {
                continue;
            }
            if (received.error != null) {
                throw received.error;
            }
            return received.packet;
        }
        throw new SocketException("socket closed");
    }

    @Override
    public void send(byte[] data, SocketAddress address) throws Exception {
        var player = tunnelPlayers.get(address);
        if (player != null) {
            player.reply.accept(data);
        } else {
            socket.send(data, address);
        }
    }

    @Override
    public int getLocalPort() {
        return socket.getLocalPort();
    }

    @Override
    public void close() {
        open = false;
        socket.close();
        queue.clear();
        tunnelPlayers.clear();
    }

    @Override
    public boolean isClosed() {
        return !open || socket.isClosed();
    }
}
