package com.jnapster.network;

import com.jnapster.library.LibraryService;
import com.jnapster.model.Peer;
import com.jnapster.model.RemoteTrack;
import com.jnapster.model.Transfer;
import com.jnapster.settings.Settings;

import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class NetworkService {

    private final Settings settings;
    private final PeerRegistry registry = new PeerRegistry();
    private final PeerClient client = new PeerClient();
    private final PeerServer server;
    private final DiscoveryService discovery;
    private final ExecutorService workers = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "network-worker");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService downloads = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "download-worker");
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService stats = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "network-stats");
        t.setDaemon(true);
        return t;
    });
    private int port = -1;

    public NetworkService(Settings settings, LibraryService library, Consumer<Transfer> onUpload) {
        this.settings = settings;
        this.server = new PeerServer(library, settings::getUserName, onUpload);
        this.discovery = new DiscoveryService(registry, settings::getUserName, Settings.DISCOVERY_PORT);
    }

    public PeerRegistry getRegistry() {
        return registry;
    }

    public int getPort() {
        return port;
    }

    public void start(Runnable onStats) throws IOException {
        int candidate = settings.getPort();
        IOException last = null;
        for (int i = 0; i < 10; i++) {
            try {
                port = server.start(candidate + i);
                break;
            } catch (BindException e) {
                last = e;
            }
        }
        if (port < 0) {
            throw last;
        }
        discovery.start(port);
        stats.scheduleWithFixedDelay(() -> refreshStats(onStats), 2, 15, TimeUnit.SECONDS);
    }

    public void stop() {
        discovery.stop();
        server.stop();
        stats.shutdownNow();
        workers.shutdownNow();
        downloads.shutdownNow();
    }

    public CompletableFuture<Peer> addPeer(String host, int peerPort) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Peer peer = new Peer(client.hello(host, peerPort), host, peerPort);
                client.stats(peer);
                registry.pin(peer);
                return peer;
            } catch (IOException e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        }, workers);
    }

    public CompletableFuture<List<RemoteTrack>> search(String query) {
        List<CompletableFuture<List<RemoteTrack>>> calls = registry.snapshot().stream()
                .map(peer -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return client.search(peer, query);
                    } catch (IOException e) {
                        return List.<RemoteTrack>of();
                    }
                }, workers))
                .toList();
        return CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).thenApply(v -> {
            List<RemoteTrack> all = new ArrayList<>();
            calls.forEach(c -> all.addAll(c.join()));
            return all;
        });
    }

    public void download(Transfer transfer, Consumer<Path> onComplete) {
        downloads.submit(() -> {
            if (transfer.isCancelled()) {
                return;
            }
            transfer.setStatus(Transfer.CONNECTING);
            try {
                Path file = client.download(transfer, settings.getDownloadFolder(), settings.getUserName());
                transfer.complete();
                onComplete.accept(file);
            } catch (IOException e) {
                if (!transfer.isCancelled()) {
                    transfer.fail(e.getMessage());
                }
            }
        });
    }

    private void refreshStats(Runnable onStats) {
        for (Peer peer : registry.snapshot()) {
            try {
                client.stats(peer);
            } catch (IOException ignored) {
            }
        }
        registry.changed();
        onStats.run();
    }
}
