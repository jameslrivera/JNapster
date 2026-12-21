package com.jnapster.player;

import com.jnapster.model.Track;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

public final class PlayerService {

    private final List<Track> queue = new ArrayList<>();
    private int index = -1;
    private MediaPlayer player;

    private final ObjectProperty<Track> current = new SimpleObjectProperty<>();
    private final BooleanProperty playing = new SimpleBooleanProperty(false);
    private final DoubleProperty volume = new SimpleDoubleProperty(0.8);
    private final ObjectProperty<Duration> position = new SimpleObjectProperty<>(Duration.ZERO);
    private final ObjectProperty<Duration> length = new SimpleObjectProperty<>(Duration.ZERO);

    public ObjectProperty<Track> currentProperty() {
        return current;
    }

    public BooleanProperty playingProperty() {
        return playing;
    }

    public DoubleProperty volumeProperty() {
        return volume;
    }

    public ObjectProperty<Duration> positionProperty() {
        return position;
    }

    public ObjectProperty<Duration> lengthProperty() {
        return length;
    }

    public void play(List<Track> tracks, int start) {
        queue.clear();
        queue.addAll(tracks);
        playAt(start);
    }

    public void toggle() {
        if (player == null) {
            if (!queue.isEmpty()) {
                playAt(Math.max(index, 0));
            }
            return;
        }
        if (playing.get()) {
            player.pause();
        } else {
            player.play();
        }
    }

    public void next() {
        if (index + 1 < queue.size()) {
            playAt(index + 1);
        } else {
            stop();
        }
    }

    public void previous() {
        if (player != null && player.getCurrentTime().toSeconds() > 3) {
            player.seek(Duration.ZERO);
        } else if (index > 0) {
            playAt(index - 1);
        }
    }

    public void seek(double fraction) {
        if (player != null && length.get().greaterThan(Duration.ZERO)) {
            player.seek(length.get().multiply(fraction));
        }
    }

    public void stop() {
        if (player != null) {
            player.stop();
            player.dispose();
            player = null;
        }
        playing.set(false);
        position.set(Duration.ZERO);
    }

    private void playAt(int i) {
        if (i < 0 || i >= queue.size()) {
            return;
        }
        stop();
        index = i;
        Track track = queue.get(i);
        current.set(track);
        try {
            MediaPlayer next = new MediaPlayer(new Media(track.file().toUri().toString()));
            next.volumeProperty().bind(volume);
            next.setOnReady(() -> length.set(next.getTotalDuration()));
            next.currentTimeProperty().addListener((obs, old, now) -> position.set(now));
            next.setOnPlaying(() -> playing.set(true));
            next.setOnPaused(() -> playing.set(false));
            next.setOnStopped(() -> playing.set(false));
            next.setOnEndOfMedia(this::next);
            next.setOnError(this::next);
            player = next;
            player.play();
        } catch (RuntimeException e) {
            next();
        }
    }
}
