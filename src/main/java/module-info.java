module com.jnapster {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.media;
    requires java.prefs;

    opens com.jnapster.ui to javafx.fxml;
    exports com.jnapster;
}
