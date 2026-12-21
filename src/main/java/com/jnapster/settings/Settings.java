package com.jnapster.settings;

import java.nio.file.Path;
import java.util.prefs.Preferences;

public final class Settings {

    public static final int DEFAULT_PORT = 6699;
    public static final int DISCOVERY_PORT = 6700;

    private final Preferences prefs = Preferences.userRoot().node("com/jnapster");

    public String getUserName() {
        return prefs.get("userName", System.getProperty("user.name", "napster"));
    }

    public void setUserName(String value) {
        prefs.put("userName", value);
    }

    public Path getShareFolder() {
        return Path.of(prefs.get("shareFolder", Path.of(System.getProperty("user.home"), "Music").toString()));
    }

    public void setShareFolder(Path value) {
        prefs.put("shareFolder", value.toString());
    }

    public Path getDownloadFolder() {
        return Path.of(prefs.get("downloadFolder", Path.of(System.getProperty("user.home"), "Music", "JNapster").toString()));
    }

    public void setDownloadFolder(Path value) {
        prefs.put("downloadFolder", value.toString());
    }

    public int getPort() {
        return prefs.getInt("port", DEFAULT_PORT);
    }

    public void setPort(int value) {
        prefs.putInt("port", value);
    }
}
