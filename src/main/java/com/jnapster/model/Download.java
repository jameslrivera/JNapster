package com.jnapster.model;

import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class Download {

    private final RemoteTrack track;
    private final DoubleProperty progress = new SimpleDoubleProperty(0);
    private final StringProperty status = new SimpleStringProperty("Queued");

    public Download(RemoteTrack track) {
        this.track = track;
    }

    public RemoteTrack getTrack() {
        return track;
    }

    public DoubleProperty progressProperty() {
        return progress;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public void update(double value, String text) {
        Platform.runLater(() -> {
            progress.set(value);
            status.set(text);
        });
    }
}
