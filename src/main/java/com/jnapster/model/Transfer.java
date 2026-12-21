package com.jnapster.model;

import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class Transfer {

    public enum Direction { DOWNLOAD, UPLOAD }

    public static final String WAITING = "Waiting...";
    public static final String CONNECTING = "Getting Info...";
    public static final String COMPLETE = "File Complete!";
    public static final String CANCELLED = "Cancelled";

    private final Direction direction;
    private final String fileName;
    private final String user;
    private final RemoteTrack remote;
    private final LongProperty size = new SimpleLongProperty();
    private final LongProperty transferred = new SimpleLongProperty();
    private final DoubleProperty progress = new SimpleDoubleProperty();
    private final DoubleProperty rate = new SimpleDoubleProperty();
    private final StringProperty status = new SimpleStringProperty(WAITING);
    private final StringProperty timeLeft = new SimpleStringProperty("");
    private volatile boolean cancelled;
    private volatile boolean finished;
    private long startedAt;
    private long lastPush;

    private Transfer(Direction direction, String fileName, String user, long size, RemoteTrack remote) {
        this.direction = direction;
        this.fileName = fileName;
        this.user = user;
        this.remote = remote;
        this.size.set(size);
    }

    public static Transfer download(RemoteTrack track) {
        return new Transfer(Direction.DOWNLOAD, track.fileName(), track.peer().getName(), track.size(), track);
    }

    public static Transfer upload(String fileName, String user, long size) {
        return new Transfer(Direction.UPLOAD, fileName, user, size, null);
    }

    public Direction getDirection() {
        return direction;
    }

    public String getFileName() {
        return fileName;
    }

    public String getUser() {
        return user;
    }

    public RemoteTrack getRemote() {
        return remote;
    }

    public LongProperty sizeProperty() {
        return size;
    }

    public LongProperty transferredProperty() {
        return transferred;
    }

    public DoubleProperty progressProperty() {
        return progress;
    }

    public DoubleProperty rateProperty() {
        return rate;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty timeLeftProperty() {
        return timeLeft;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public boolean isFinished() {
        return finished;
    }

    public void cancel() {
        if (!finished) {
            cancelled = true;
            finish(CANCELLED);
        }
    }

    public void begin(long total) {
        startedAt = System.currentTimeMillis();
        String active = direction == Direction.DOWNLOAD ? "Downloading..." : "Uploading...";
        Platform.runLater(() -> {
            size.set(total);
            status.set(active);
        });
    }

    public void setStatus(String text) {
        Platform.runLater(() -> status.set(text));
    }

    public void progress(long bytes, long total) {
        long now = System.currentTimeMillis();
        if (now - lastPush < 150 && bytes < total) {
            return;
        }
        lastPush = now;
        double seconds = Math.max((now - startedAt) / 1000.0, 0.001);
        double bytesPerSecond = bytes / seconds;
        double fraction = total == 0 ? 1 : (double) bytes / total;
        String left = bytesPerSecond > 0 ? clock((long) ((total - bytes) / bytesPerSecond)) : "";
        Platform.runLater(() -> {
            transferred.set(bytes);
            progress.set(fraction);
            rate.set(bytesPerSecond);
            timeLeft.set(left);
        });
    }

    public void complete() {
        Platform.runLater(() -> {
            transferred.set(size.get());
            progress.set(1);
        });
        finish(COMPLETE);
    }

    public void fail(String reason) {
        finish(reason == null || reason.isBlank() ? "Failed" : "Failed: " + reason);
    }

    private void finish(String text) {
        finished = true;
        Platform.runLater(() -> {
            status.set(text);
            timeLeft.set("");
            rate.set(0);
        });
    }

    private static String clock(long seconds) {
        return String.format("%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
    }
}
