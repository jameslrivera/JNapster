package com.jnapster.library;

import com.jnapster.model.Track;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

public final class LibraryService {

    private static final Set<String> EXTENSIONS = Set.of("mp3", "mp4", "m4a", "aac", "wav", "aif", "aiff");

    private final ObservableList<Track> tracks = FXCollections.observableArrayList();
    private final List<Track> snapshot = new CopyOnWriteArrayList<>();

    public ObservableList<Track> getTracks() {
        return tracks;
    }

    public void scan(Path folder, Runnable onDone) {
        Thread worker = new Thread(() -> {
            List<Track> found = load(folder);
            snapshot.clear();
            snapshot.addAll(found);
            Platform.runLater(() -> {
                tracks.setAll(found);
                if (onDone != null) {
                    onDone.run();
                }
            });
        }, "library-scan");
        worker.setDaemon(true);
        worker.start();
    }

    public void add(Path file) {
        try {
            Track track = Track.fromFile(file, Files.size(file));
            snapshot.add(track);
            Platform.runLater(() -> tracks.add(track));
        } catch (IOException ignored) {
        }
    }

    public List<Track> search(String query) {
        if (query == null || query.isBlank()) {
            return List.copyOf(snapshot);
        }
        return snapshot.stream().filter(t -> t.matches(query.trim())).toList();
    }

    public int fileCount() {
        return snapshot.size();
    }

    public long totalBytes() {
        return snapshot.stream().mapToLong(Track::size).sum();
    }

    public Optional<Track> findById(String id) {
        return snapshot.stream().filter(t -> t.id().equals(id)).findFirst();
    }

    private List<Track> load(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(LibraryService::isAudio)
                    .map(LibraryService::toTrack)
                    .flatMap(Optional::stream)
                    .sorted((a, b) -> a.artist().compareToIgnoreCase(b.artist()) != 0
                            ? a.artist().compareToIgnoreCase(b.artist())
                            : a.title().compareToIgnoreCase(b.title()))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static boolean isAudio(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static Optional<Track> toTrack(Path file) {
        try {
            return Optional.of(Track.fromFile(file, Files.size(file)));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
