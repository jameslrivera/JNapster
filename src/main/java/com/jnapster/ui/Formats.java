package com.jnapster.ui;

import javafx.util.Duration;

public final class Formats {

    private Formats() {
    }

    public static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.0f KB", kb);
        }
        return String.format("%.1f MB", kb / 1024.0);
    }

    public static String time(Duration duration) {
        if (duration == null || duration.isUnknown() || duration.isIndefinite()) {
            return "0:00";
        }
        int total = (int) Math.floor(duration.toSeconds());
        return String.format("%d:%02d", total / 60, total % 60);
    }
}
