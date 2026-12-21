package com.jnapster.model;

import java.nio.file.Path;

public record Track(String id, Path file, String artist, String title, long size) {

    public static Track fromFile(Path file, long size) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String artist = "Unknown Artist";
        String title = base;
        int dash = base.indexOf(" - ");
        if (dash > 0) {
            artist = base.substring(0, dash).trim();
            title = base.substring(dash + 3).trim();
        }
        String id = Integer.toHexString(file.toAbsolutePath().toString().hashCode());
        return new Track(id, file, artist, title, size);
    }

    public String fileName() {
        return file.getFileName().toString();
    }

    public boolean matches(String query) {
        String text = (artist + " " + title + " " + fileName()).toLowerCase();
        for (String word : query.toLowerCase().trim().split("\\s+")) {
            if (!word.isEmpty() && !text.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
