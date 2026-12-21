package com.jnapster.ui;

import javafx.util.Duration;

public final class Formats {

    private Formats() {
    }

    public static String bytes(long value) {
        return String.format("%,d", value);
    }

    public static String partial(long done, long total, boolean finished) {
        if (finished || done <= 0 || done >= total) {
            return bytes(total);
        }
        return bytes(done) + " of " + bytes(total);
    }

    public static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.0f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format("%.1f MB", mb);
        }
        return String.format("%.2f GB", mb / 1024.0);
    }

    public static String gigabytes(long bytes) {
        return String.format("%,.0f", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    public static String rate(double bytesPerSecond) {
        if (bytesPerSecond <= 0) {
            return "";
        }
        return String.format("%.2f k/s", bytesPerSecond / 1024.0);
    }

    public static String time(Duration duration) {
        if (duration == null || duration.isUnknown() || duration.isIndefinite()) {
            return "0:00";
        }
        int total = (int) Math.floor(duration.toSeconds());
        return String.format("%d:%02d", total / 60, total % 60);
    }
}
