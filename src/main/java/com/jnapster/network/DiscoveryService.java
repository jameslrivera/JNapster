package com.jnapster.network;

import com.jnapster.model.Peer;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.net.StandardSocketOptions;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class DiscoveryService {

    private final String instanceId = UUID.randomUUID().toString();
    private final PeerRegistry registry;
    private final Supplier<String> userName;
    private final int discoveryPort;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "discovery-announce");
        t.setDaemon(true);
        return t;
    });
    private DatagramSocket socket;
    private int tcpPort;

    public DiscoveryService(PeerRegistry registry, Supplier<String> userName, int discoveryPort) {
        this.registry = registry;
        this.userName = userName;
        this.discoveryPort = discoveryPort;
    }

    public void start(int tcpPort) throws IOException {
        this.tcpPort = tcpPort;
        socket = new DatagramSocket(null);
        socket.setReuseAddress(true);
        if (socket.supportedOptions().contains(StandardSocketOptions.SO_REUSEPORT)) {
            socket.setOption(StandardSocketOptions.SO_REUSEPORT, true);
        }
        socket.setBroadcast(true);
        socket.bind(new InetSocketAddress(discoveryPort));
        Thread listener = new Thread(this::listen, "discovery-listen");
        listener.setDaemon(true);
        listener.start();
        scheduler.scheduleAtFixedRate(this::announce, 0, 5, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(registry::prune, 10, 10, TimeUnit.SECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
        if (socket != null) {
            socket.close();
        }
    }

    private void announce() {
        String message = String.join(Protocol.SEP, Protocol.MAGIC, instanceId, Protocol.clean(userName.get()), Integer.toString(tcpPort));
        byte[] data = message.getBytes(StandardCharsets.UTF_8);
        try {
            socket.send(new DatagramPacket(data, data.length, InetAddress.getByName("255.255.255.255"), discoveryPort));
        } catch (IOException ignored) {
        }
    }

    private void listen() {
        byte[] buffer = new byte[1024];
        while (!socket.isClosed()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(packet);
            } catch (SocketException e) {
                return;
            } catch (IOException e) {
                continue;
            }
            String[] f = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).split(Protocol.SEP, -1);
            if (f.length != 4 || !f[0].equals(Protocol.MAGIC) || f[1].equals(instanceId)) {
                continue;
            }
            try {
                registry.seen(new Peer(f[2], packet.getAddress().getHostAddress(), Integer.parseInt(f[3])));
            } catch (NumberFormatException ignored) {
            }
        }
    }
}
