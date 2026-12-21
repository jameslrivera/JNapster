package com.jnapster.ui;

import com.jnapster.library.LibraryService;
import com.jnapster.model.Download;
import com.jnapster.model.Peer;
import com.jnapster.model.RemoteTrack;
import com.jnapster.model.Track;
import com.jnapster.network.NetworkService;
import com.jnapster.player.PlayerService;
import com.jnapster.settings.Settings;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.DirectoryChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class MainController {

    @FXML private Label statusLabel;
    @FXML private TextField libraryFilter;
    @FXML private TableView<Track> libraryTable;
    @FXML private TableColumn<Track, String> libArtistCol;
    @FXML private TableColumn<Track, String> libTitleCol;
    @FXML private TableColumn<Track, String> libSizeCol;
    @FXML private TextField searchField;
    @FXML private TableView<RemoteTrack> resultsTable;
    @FXML private TableColumn<RemoteTrack, String> resArtistCol;
    @FXML private TableColumn<RemoteTrack, String> resTitleCol;
    @FXML private TableColumn<RemoteTrack, String> resSizeCol;
    @FXML private TableColumn<RemoteTrack, String> resPeerCol;
    @FXML private Label searchStatus;
    @FXML private TableView<Download> downloadsTable;
    @FXML private TableColumn<Download, String> dlTitleCol;
    @FXML private TableColumn<Download, String> dlPeerCol;
    @FXML private TableColumn<Download, Double> dlProgressCol;
    @FXML private TableColumn<Download, String> dlStatusCol;
    @FXML private TextField peerHostField;
    @FXML private TextField peerPortField;
    @FXML private ListView<Peer> peerList;
    @FXML private Label peerStatus;
    @FXML private TextField userNameField;
    @FXML private TextField shareFolderField;
    @FXML private TextField downloadFolderField;
    @FXML private Button playButton;
    @FXML private Label nowPlayingLabel;
    @FXML private Slider seekSlider;
    @FXML private Label timeLabel;
    @FXML private Slider volumeSlider;

    private final Settings settings = new Settings();
    private final LibraryService library = new LibraryService();
    private final PlayerService player = new PlayerService();
    private final NetworkService network = new NetworkService(settings, library);
    private final ObservableList<RemoteTrack> results = FXCollections.observableArrayList();
    private final ObservableList<Download> downloads = FXCollections.observableArrayList();
    private FilteredList<Track> filteredLibrary;

    @FXML
    private void initialize() {
        setupLibrary();
        setupSearch();
        setupDownloads();
        setupPeers();
        setupSettings();
        setupPlayer();
        library.scan(settings.getShareFolder(), this::updateStatus);
        try {
            network.start();
        } catch (IOException e) {
            peerStatus.setText("Network unavailable: " + e.getMessage());
        }
        updateStatus();
    }

    public void shutdown() {
        player.stop();
        network.stop();
    }

    private void setupLibrary() {
        filteredLibrary = new FilteredList<>(library.getTracks(), t -> true);
        libraryFilter.textProperty().addListener((obs, old, text) ->
                filteredLibrary.setPredicate(t -> text == null || text.isBlank() || t.matches(text.trim())));
        libraryTable.setItems(filteredLibrary);
        libArtistCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().artist()));
        libTitleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        libSizeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.size(c.getValue().size())));
        libraryTable.setRowFactory(table -> {
            TableRow<Track> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    player.play(List.copyOf(filteredLibrary), row.getIndex());
                }
            });
            return row;
        });
        library.getTracks().addListener((javafx.collections.ListChangeListener<Track>) c -> updateStatus());
    }

    private void setupSearch() {
        resultsTable.setItems(results);
        resArtistCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().artist()));
        resTitleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        resSizeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.size(c.getValue().size())));
        resPeerCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().peer().getName()));
        resultsTable.setRowFactory(table -> {
            TableRow<RemoteTrack> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    startDownload(row.getItem());
                }
            });
            return row;
        });
    }

    private void setupDownloads() {
        downloadsTable.setItems(downloads);
        dlTitleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTrack().fileName()));
        dlPeerCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTrack().peer().getName()));
        dlStatusCol.setCellValueFactory(c -> c.getValue().statusProperty());
        dlProgressCol.setCellValueFactory(c -> c.getValue().progressProperty().asObject());
        dlProgressCol.setCellFactory(col -> new TableCell<>() {
            private final ProgressBar bar = new ProgressBar(0);

            {
                bar.setMaxWidth(Double.MAX_VALUE);
            }

            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setGraphic(null);
                } else {
                    bar.setProgress(value);
                    setGraphic(bar);
                }
            }
        });
    }

    private void setupPeers() {
        peerList.setItems(network.getRegistry().getPeers());
        network.getRegistry().getPeers().addListener((javafx.collections.ListChangeListener<Peer>) c -> updateStatus());
        peerPortField.setText(Integer.toString(Settings.DEFAULT_PORT));
    }

    private void setupSettings() {
        userNameField.setText(settings.getUserName());
        shareFolderField.setText(settings.getShareFolder().toString());
        downloadFolderField.setText(settings.getDownloadFolder().toString());
    }

    private void setupPlayer() {
        volumeSlider.valueProperty().bindBidirectional(player.volumeProperty());
        player.currentProperty().addListener((obs, old, track) ->
                nowPlayingLabel.setText(track == null ? "Nothing playing" : track.artist() + " - " + track.title()));
        player.playingProperty().addListener((obs, old, playing) -> playButton.setText(playing ? "⏸" : "▶"));
        timeLabel.textProperty().bind(Bindings.createStringBinding(
                () -> Formats.time(player.positionProperty().get()) + " / " + Formats.time(player.lengthProperty().get()),
                player.positionProperty(), player.lengthProperty()));
        player.positionProperty().addListener((obs, old, now) -> {
            Duration total = player.lengthProperty().get();
            if (!seekSlider.isValueChanging() && total != null && total.toMillis() > 0) {
                seekSlider.setValue(now.toMillis() / total.toMillis());
            }
        });
        seekSlider.valueChangingProperty().addListener((obs, was, changing) -> {
            if (!changing) {
                player.seek(seekSlider.getValue());
            }
        });
        seekSlider.setOnMouseReleased(e -> player.seek(seekSlider.getValue()));
    }

    private void updateStatus() {
        String port = network.getPort() > 0 ? "Port " + network.getPort() : "Offline";
        statusLabel.setText(settings.getUserName() + "  ·  Sharing " + library.getTracks().size()
                + " files  ·  " + network.getRegistry().getPeers().size() + " peers  ·  " + port);
    }

    private void startDownload(RemoteTrack track) {
        Download download = new Download(track);
        downloads.add(0, download);
        network.download(download, file -> {
            Path share = settings.getShareFolder().toAbsolutePath();
            if (file.toAbsolutePath().startsWith(share)) {
                library.add(file);
            }
        });
    }

    @FXML
    private void onRescan() {
        library.scan(settings.getShareFolder(), this::updateStatus);
    }

    @FXML
    private void onSearch() {
        String query = searchField.getText();
        if (query == null || query.isBlank()) {
            return;
        }
        if (network.getRegistry().snapshot().isEmpty()) {
            searchStatus.setText("No peers connected yet. Add one on the Peers tab.");
            return;
        }
        searchStatus.setText("Searching...");
        results.clear();
        network.search(query.trim()).thenAccept(found -> Platform.runLater(() -> {
            results.setAll(found);
            searchStatus.setText(found.size() + " results");
        }));
    }

    @FXML
    private void onDownloadSelected() {
        RemoteTrack selected = resultsTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            startDownload(selected);
        }
    }

    @FXML
    private void onAddPeer() {
        String host = peerHostField.getText() == null ? "" : peerHostField.getText().trim();
        if (host.isEmpty()) {
            peerStatus.setText("Enter a host or IP address.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(peerPortField.getText().trim());
        } catch (NumberFormatException e) {
            peerStatus.setText("Port must be a number.");
            return;
        }
        peerStatus.setText("Connecting to " + host + ":" + port + "...");
        network.addPeer(host, port).whenComplete((peer, error) -> Platform.runLater(() ->
                peerStatus.setText(error == null ? "Connected to " + peer.getName() : "Could not connect: " + error.getCause().getMessage())));
    }

    @FXML
    private void onRemovePeer() {
        Peer selected = peerList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            network.getRegistry().remove(selected);
        }
    }

    @FXML
    private void onChooseShareFolder() {
        File folder = chooseFolder(shareFolderField.getText());
        if (folder != null) {
            shareFolderField.setText(folder.getAbsolutePath());
        }
    }

    @FXML
    private void onChooseDownloadFolder() {
        File folder = chooseFolder(downloadFolderField.getText());
        if (folder != null) {
            downloadFolderField.setText(folder.getAbsolutePath());
        }
    }

    @FXML
    private void onSaveSettings() {
        String name = userNameField.getText() == null ? "" : userNameField.getText().trim();
        if (!name.isEmpty()) {
            settings.setUserName(name);
        }
        settings.setShareFolder(Path.of(shareFolderField.getText()));
        settings.setDownloadFolder(Path.of(downloadFolderField.getText()));
        library.scan(settings.getShareFolder(), this::updateStatus);
        updateStatus();
    }

    @FXML
    private void onTogglePlay() {
        if (player.currentProperty().get() == null && !filteredLibrary.isEmpty()) {
            int index = Math.max(libraryTable.getSelectionModel().getSelectedIndex(), 0);
            player.play(List.copyOf(filteredLibrary), index);
        } else {
            player.toggle();
        }
    }

    @FXML
    private void onNext() {
        player.next();
    }

    @FXML
    private void onPrevious() {
        player.previous();
    }

    private File chooseFolder(String current) {
        DirectoryChooser chooser = new DirectoryChooser();
        File start = current == null ? null : new File(current);
        if (start != null && start.isDirectory()) {
            chooser.setInitialDirectory(start);
        }
        return chooser.showDialog(libraryTable.getScene().getWindow());
    }
}
