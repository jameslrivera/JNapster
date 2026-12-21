package com.jnapster.ui;

import com.jnapster.library.LibraryService;
import com.jnapster.model.Peer;
import com.jnapster.model.RemoteTrack;
import com.jnapster.model.Track;
import com.jnapster.model.Transfer;
import com.jnapster.network.NetworkService;
import com.jnapster.player.PlayerService;
import com.jnapster.settings.Settings;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainController {

    @FXML private ToggleButton libraryNav;
    @FXML private ToggleButton searchNav;
    @FXML private ToggleButton hotListNav;
    @FXML private ToggleButton transferNav;
    @FXML private ToggleButton preferencesNav;
    @FXML private VBox libraryView;
    @FXML private VBox searchView;
    @FXML private VBox hotListView;
    @FXML private VBox transferView;
    @FXML private VBox preferencesView;

    @FXML private TextField libraryFilter;
    @FXML private TableView<Track> libraryTable;
    @FXML private TableColumn<Track, String> libFileCol;
    @FXML private TableColumn<Track, String> libSizeCol;
    @FXML private TableColumn<Track, String> libArtistCol;
    @FXML private TableColumn<Track, String> libTitleCol;

    @FXML private TextField artistField;
    @FXML private TextField titleField;
    @FXML private TableView<RemoteTrack> resultsTable;
    @FXML private TableColumn<RemoteTrack, String> resFileCol;
    @FXML private TableColumn<RemoteTrack, String> resSizeCol;
    @FXML private TableColumn<RemoteTrack, String> resArtistCol;
    @FXML private TableColumn<RemoteTrack, String> resTitleCol;
    @FXML private TableColumn<RemoteTrack, String> resUserCol;
    @FXML private Label searchStatus;

    @FXML private TextField peerHostField;
    @FXML private TextField peerPortField;
    @FXML private TableView<Peer> peerTable;
    @FXML private TableColumn<Peer, String> peerNameCol;
    @FXML private TableColumn<Peer, String> peerAddressCol;
    @FXML private TableColumn<Peer, String> peerFilesCol;
    @FXML private TableColumn<Peer, String> peerBytesCol;
    @FXML private Label peerStatus;

    @FXML private TableView<Transfer> downloadsTable;
    @FXML private TableColumn<Transfer, String> dlFileCol;
    @FXML private TableColumn<Transfer, String> dlSizeCol;
    @FXML private TableColumn<Transfer, String> dlUserCol;
    @FXML private TableColumn<Transfer, String> dlStatusCol;
    @FXML private TableColumn<Transfer, Double> dlProgressCol;
    @FXML private TableColumn<Transfer, String> dlRateCol;
    @FXML private TableColumn<Transfer, String> dlTimeCol;
    @FXML private TableView<Transfer> uploadsTable;
    @FXML private TableColumn<Transfer, String> upFileCol;
    @FXML private TableColumn<Transfer, String> upSizeCol;
    @FXML private TableColumn<Transfer, String> upUserCol;
    @FXML private TableColumn<Transfer, String> upStatusCol;
    @FXML private TableColumn<Transfer, Double> upProgressCol;
    @FXML private TableColumn<Transfer, String> upRateCol;
    @FXML private TableColumn<Transfer, String> upTimeCol;
    @FXML private Label concurrentDownloads;
    @FXML private Label concurrentUploads;

    @FXML private TextField userNameField;
    @FXML private TextField shareFolderField;
    @FXML private TextField downloadFolderField;

    @FXML private Button playButton;
    @FXML private Label nowPlayingLabel;
    @FXML private Slider seekSlider;
    @FXML private Label timeLabel;
    @FXML private Slider volumeSlider;
    @FXML private Label statusLabel;
    @FXML private Label networkLabel;

    private final Settings settings = new Settings();
    private final LibraryService library = new LibraryService();
    private final PlayerService player = new PlayerService();
    private final ObservableList<RemoteTrack> results = FXCollections.observableArrayList();
    private final ObservableList<Transfer> downloads = FXCollections.observableArrayList(
            t -> new Observable[]{t.statusProperty()});
    private final ObservableList<Transfer> uploads = FXCollections.observableArrayList(
            t -> new Observable[]{t.statusProperty()});
    private final NetworkService network = new NetworkService(settings, library,
            upload -> Platform.runLater(() -> uploads.add(0, upload)));
    private FilteredList<Track> filteredLibrary;

    @FXML
    private void initialize() {
        setupNavigation();
        setupLibrary();
        setupSearch();
        setupHotList();
        setupTransfers();
        setupPreferences();
        setupPlayer();
        List.of(libraryTable, resultsTable, peerTable, downloadsTable, uploadsTable)
                .forEach(table -> table.setPlaceholder(new Label("")));
        library.scan(settings.getShareFolder(), this::updateStatus);
        try {
            network.start(() -> Platform.runLater(this::updateStatus));
        } catch (IOException e) {
            peerStatus.setText("Network unavailable: " + e.getMessage());
        }
        updateStatus();
    }

    public void shutdown() {
        player.stop();
        network.stop();
    }

    private void setupNavigation() {
        ToggleGroup group = new ToggleGroup();
        Map<ToggleButton, Node> views = Map.of(
                libraryNav, libraryView,
                searchNav, searchView,
                hotListNav, hotListView,
                transferNav, transferView,
                preferencesNav, preferencesView);
        views.keySet().forEach(button -> button.setToggleGroup(group));
        group.selectedToggleProperty().addListener((obs, old, selected) -> {
            if (selected == null) {
                old.setSelected(true);
                return;
            }
            views.forEach((button, view) -> view.setVisible(button == selected));
        });
        libraryNav.setSelected(true);
    }

    private void setupLibrary() {
        filteredLibrary = new FilteredList<>(library.getTracks(), t -> true);
        libraryFilter.textProperty().addListener((obs, old, text) ->
                filteredLibrary.setPredicate(t -> text == null || text.isBlank() || t.matches(text)));
        libraryTable.setItems(filteredLibrary);
        libFileCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().fileName()));
        libSizeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.bytes(c.getValue().size())));
        libArtistCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().artist()));
        libTitleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        libraryTable.setRowFactory(table -> {
            TableRow<Track> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    player.play(List.copyOf(filteredLibrary), row.getIndex());
                }
            });
            return row;
        });
        library.getTracks().addListener((ListChangeListener<Track>) c -> updateStatus());
    }

    private void setupSearch() {
        resultsTable.setItems(results);
        resultsTable.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        resFileCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().fileName()));
        resSizeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.bytes(c.getValue().size())));
        resArtistCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().artist()));
        resTitleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        resUserCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().peer().getName()));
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

    private void setupHotList() {
        peerTable.setItems(network.getRegistry().getPeers());
        peerNameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        peerAddressCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAddress()));
        peerFilesCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.bytes(c.getValue().getFileCount())));
        peerBytesCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formats.size(c.getValue().getTotalBytes())));
        network.getRegistry().getPeers().addListener((ListChangeListener<Peer>) c -> {
            peerTable.refresh();
            updateStatus();
        });
        peerPortField.setText(Integer.toString(Settings.DEFAULT_PORT));
    }

    private void setupTransfers() {
        downloadsTable.setItems(downloads);
        uploadsTable.setItems(uploads);
        bindTransferTable(dlFileCol, dlSizeCol, dlUserCol, dlStatusCol, dlProgressCol, dlRateCol, dlTimeCol, "download-bar");
        bindTransferTable(upFileCol, upSizeCol, upUserCol, upStatusCol, upProgressCol, upRateCol, upTimeCol, "upload-bar");
        downloads.addListener((ListChangeListener<Transfer>) c -> updateConcurrent());
        uploads.addListener((ListChangeListener<Transfer>) c -> updateConcurrent());
        downloadsTable.focusedProperty().addListener((obs, old, focused) -> {
            if (focused) {
                uploadsTable.getSelectionModel().clearSelection();
            }
        });
        uploadsTable.focusedProperty().addListener((obs, old, focused) -> {
            if (focused) {
                downloadsTable.getSelectionModel().clearSelection();
            }
        });
    }

    private void bindTransferTable(TableColumn<Transfer, String> file, TableColumn<Transfer, String> size,
                                   TableColumn<Transfer, String> user, TableColumn<Transfer, String> status,
                                   TableColumn<Transfer, Double> progress, TableColumn<Transfer, String> rate,
                                   TableColumn<Transfer, String> time, String variant) {
        file.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFileName()));
        size.setCellValueFactory(c -> {
            Transfer t = c.getValue();
            return Bindings.createStringBinding(
                    () -> Formats.partial(t.transferredProperty().get(), t.sizeProperty().get(), t.isFinished()),
                    t.transferredProperty(), t.sizeProperty(), t.statusProperty());
        });
        user.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUser()));
        status.setCellValueFactory(c -> c.getValue().statusProperty());
        progress.setCellValueFactory(c -> {
            Transfer t = c.getValue();
            return Bindings.createObjectBinding(
                    () -> t.isFinished() ? null : t.progressProperty().get(),
                    t.progressProperty(), t.statusProperty());
        });
        progress.setCellFactory(col -> new ProgressCell<>(variant));
        rate.setCellValueFactory(c -> {
            Transfer t = c.getValue();
            return Bindings.createStringBinding(() -> Formats.rate(t.rateProperty().get()), t.rateProperty());
        });
        time.setCellValueFactory(c -> c.getValue().timeLeftProperty());
    }

    private void setupPreferences() {
        userNameField.setText(settings.getUserName());
        shareFolderField.setText(settings.getShareFolder().toString());
        downloadFolderField.setText(settings.getDownloadFolder().toString());
    }

    private void setupPlayer() {
        volumeSlider.valueProperty().bindBidirectional(player.volumeProperty());
        player.currentProperty().addListener((obs, old, track) ->
                nowPlayingLabel.setText(track == null ? "Nothing playing" : track.artist() + " - " + track.title()));
        player.playingProperty().addListener((obs, old, playing) -> playButton.setText(playing ? "▮▮" : "▶"));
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
        String state = network.getPort() > 0 ? "Online" : "Offline";
        statusLabel.setText(state + " (" + settings.getUserName() + "): Sharing " + library.getTracks().size() + " files.");
        List<Peer> peers = network.getRegistry().getPeers();
        long files = peers.stream().mapToLong(Peer::getFileCount).sum();
        long bytes = peers.stream().mapToLong(Peer::getTotalBytes).sum();
        networkLabel.setText("Currently " + Formats.bytes(files) + " files (" + Formats.gigabytes(bytes)
                + " gigabytes) available in " + peers.size() + " libraries.");
    }

    private void updateConcurrent() {
        long active = downloads.stream().filter(t -> !t.isFinished()).count();
        long sending = uploads.stream().filter(t -> !t.isFinished()).count();
        concurrentDownloads.setText("Concurrent Downloads:   " + active);
        concurrentUploads.setText("Concurrent Uploads:   " + sending);
    }

    private void startDownload(RemoteTrack track) {
        Transfer transfer = Transfer.download(track);
        downloads.add(0, transfer);
        network.download(transfer, file -> {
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
    private void onPlaySelected() {
        if (filteredLibrary.isEmpty()) {
            return;
        }
        int index = Math.max(libraryTable.getSelectionModel().getSelectedIndex(), 0);
        player.play(List.copyOf(filteredLibrary), index);
    }

    @FXML
    private void onSearch() {
        String query = (text(artistField) + " " + text(titleField)).trim();
        if (query.isEmpty()) {
            searchStatus.setText("Enter an artist or title.");
            return;
        }
        if (network.getRegistry().snapshot().isEmpty()) {
            searchStatus.setText("No users connected. Add one on the Hot List.");
            return;
        }
        searchStatus.setText("Searching...");
        results.clear();
        network.search(query).thenAccept(found -> Platform.runLater(() -> {
            results.setAll(found);
            searchStatus.setText(found.size() + " songs found.");
        }));
    }

    @FXML
    private void onClearSearch() {
        artistField.clear();
        titleField.clear();
        results.clear();
        searchStatus.setText("");
    }

    @FXML
    private void onDownloadSelected() {
        List<RemoteTrack> selected = new ArrayList<>(resultsTable.getSelectionModel().getSelectedItems());
        selected.forEach(this::startDownload);
        if (!selected.isEmpty()) {
            transferNav.setSelected(true);
        }
    }

    @FXML
    private void onAddPeer() {
        String host = text(peerHostField);
        if (host.isEmpty()) {
            peerStatus.setText("Enter a host or IP address.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(text(peerPortField));
        } catch (NumberFormatException e) {
            peerStatus.setText("Port must be a number.");
            return;
        }
        peerStatus.setText("Connecting to " + host + ":" + port + "...");
        network.addPeer(host, port).whenComplete((peer, error) -> Platform.runLater(() ->
                peerStatus.setText(error == null ? "Added " + peer.getName() + "." : "Could not connect: " + error.getCause().getMessage())));
    }

    @FXML
    private void onRemovePeer() {
        Peer selected = peerTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            network.getRegistry().remove(selected);
        }
    }

    @FXML
    private void onClearFinished() {
        downloads.removeIf(Transfer::isFinished);
        uploads.removeIf(Transfer::isFinished);
    }

    @FXML
    private void onCancelTransfer() {
        List<Transfer> selected = new ArrayList<>(downloadsTable.getSelectionModel().getSelectedItems());
        selected.addAll(uploadsTable.getSelectionModel().getSelectedItems());
        selected.forEach(Transfer::cancel);
        updateConcurrent();
    }

    @FXML
    private void onShowPreferences() {
        preferencesNav.setSelected(true);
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
        String name = text(userNameField);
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
        if (player.currentProperty().get() == null) {
            onPlaySelected();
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

    @FXML
    private void onAbout() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("About JNapster");
        alert.setHeaderText("JNapster v1.0");
        alert.setContentText("Peer-to-peer music sharing.");
        alert.getDialogPane().getStylesheets().addAll(libraryTable.getScene().getStylesheets());
        alert.showAndWait();
    }

    @FXML
    private void onExit() {
        Platform.exit();
    }

    private File chooseFolder(String current) {
        DirectoryChooser chooser = new DirectoryChooser();
        File start = current == null ? null : new File(current);
        if (start != null && start.isDirectory()) {
            chooser.setInitialDirectory(start);
        }
        return chooser.showDialog(libraryTable.getScene().getWindow());
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }
}
