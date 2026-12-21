package com.jnapster.network;

import com.jnapster.model.Peer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class PeerRegistry {

    private static final long EXPIRY_MS = 20000;

    private final Map<Peer, Peer> peers = new ConcurrentHashMap<>();
    private final Set<Peer> pinned = ConcurrentHashMap.newKeySet();
    private final ObservableList<Peer> observable = FXCollections.observableArrayList();

    public ObservableList<Peer> getPeers() {
        return observable;
    }

    public List<Peer> snapshot() {
        return List.copyOf(peers.values());
    }

    public void seen(Peer peer) {
        Peer existing = peers.putIfAbsent(peer, peer);
        if (existing != null) {
            existing.touch();
        } else {
            refresh();
        }
    }

    public void pin(Peer peer) {
        pinned.add(peer);
        seen(peer);
    }

    public void remove(Peer peer) {
        pinned.remove(peer);
        if (peers.remove(peer) != null) {
            refresh();
        }
    }

    public void prune() {
        long now = System.currentTimeMillis();
        boolean changed = peers.values().removeIf(p -> !pinned.contains(p) && now - p.getLastSeen() > EXPIRY_MS);
        if (changed) {
            refresh();
        }
    }

    public void changed() {
        refresh();
    }

    private void refresh() {
        List<Peer> copy = snapshot();
        Platform.runLater(() -> observable.setAll(copy));
    }
}
