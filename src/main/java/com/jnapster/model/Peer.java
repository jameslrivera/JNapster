package com.jnapster.model;

import java.util.Objects;

public final class Peer {

    private final String name;
    private final String host;
    private final int port;
    private volatile long lastSeen;
    private volatile int fileCount;
    private volatile long totalBytes;

    public Peer(String name, String host, int port) {
        this.name = name;
        this.host = host;
        this.port = port;
        this.lastSeen = System.currentTimeMillis();
    }

    public String getName() {
        return name;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public int getFileCount() {
        return fileCount;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public void setStats(int files, long bytes) {
        this.fileCount = files;
        this.totalBytes = bytes;
    }

    public void touch() {
        lastSeen = System.currentTimeMillis();
    }

    public String getAddress() {
        return host + ":" + port;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Peer other)) {
            return false;
        }
        return port == other.port && host.equals(other.host);
    }

    @Override
    public int hashCode() {
        return Objects.hash(host, port);
    }

    @Override
    public String toString() {
        return name + "  (" + getAddress() + ")  " + fileCount + " files";
    }
}
