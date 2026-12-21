package com.jnapster.network;

import com.jnapster.library.LibraryService;
import com.jnapster.model.Track;
import com.jnapster.model.Transfer;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class PeerServer {

    private final LibraryService library;
    private final Supplier<String> userName;
    private final Consumer<Transfer> onUpload;
    private final ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "peer-server");
        t.setDaemon(true);
        return t;
    });
    private ServerSocket server;

    public PeerServer(LibraryService library, Supplier<String> userName, Consumer<Transfer> onUpload) {
        this.library = library;
        this.userName = userName;
        this.onUpload = onUpload;
    }

    public int start(int port) throws IOException {
        server = new ServerSocket(port);
        Thread acceptor = new Thread(this::acceptLoop, "peer-accept");
        acceptor.setDaemon(true);
        acceptor.start();
        return server.getLocalPort();
    }

    public void stop() {
        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
        }
        pool.shutdownNow();
    }

    private void acceptLoop() {
        while (!server.isClosed()) {
            try {
                Socket socket = server.accept();
                pool.submit(() -> handle(socket));
            } catch (IOException e) {
                return;
            }
        }
    }

    private void handle(Socket socket) {
        try (socket) {
            socket.setSoTimeout(Protocol.TIMEOUT_MS);
            InputStream in = socket.getInputStream();
            OutputStream out = new BufferedOutputStream(socket.getOutputStream());
            String line = Protocol.readLine(in);
            if (line == null) {
                return;
            }
            String[] parts = line.split(" ", 2);
            String command = parts[0];
            String argument = parts.length > 1 ? parts[1] : "";
            switch (command) {
                case Protocol.HELLO -> Protocol.writeLine(out, Protocol.MAGIC + " " + Protocol.clean(userName.get()));
                case Protocol.STATS -> Protocol.writeLine(out, Protocol.STATS + " " + library.fileCount() + " " + library.totalBytes());
                case Protocol.SEARCH -> sendResults(out, argument);
                case Protocol.GET -> sendFile(socket, out, argument);
                default -> Protocol.writeLine(out, Protocol.ERR + " unknown command");
            }
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private void sendResults(OutputStream out, String query) throws IOException {
        for (Track track : library.search(query)) {
            Protocol.writeLine(out, String.join(Protocol.SEP,
                    Protocol.RESULT,
                    track.id(),
                    Protocol.clean(track.artist()),
                    Protocol.clean(track.title()),
                    Protocol.clean(track.fileName()),
                    Long.toString(track.size())));
        }
        Protocol.writeLine(out, Protocol.END);
    }

    private void sendFile(Socket socket, OutputStream out, String argument) throws IOException {
        String[] parts = argument.split(Protocol.SEP, 2);
        String id = parts[0].trim();
        String requester = parts.length > 1 && !parts[1].isBlank() ? parts[1].trim() : socket.getInetAddress().getHostAddress();
        Optional<Track> track = library.findById(id);
        if (track.isEmpty() || !Files.isRegularFile(track.get().file())) {
            Protocol.writeLine(out, Protocol.ERR + " not found");
            return;
        }
        long size = Files.size(track.get().file());
        Transfer upload = Transfer.upload(track.get().fileName(), requester, size);
        onUpload.accept(upload);
        socket.setSoTimeout(30000);
        Protocol.writeLine(out, Protocol.OK + " " + size);
        upload.begin(size);
        try (InputStream file = Files.newInputStream(track.get().file())) {
            byte[] buffer = new byte[64 * 1024];
            long sent = 0;
            int read;
            while ((read = file.read(buffer)) != -1) {
                if (upload.isCancelled()) {
                    return;
                }
                out.write(buffer, 0, read);
                sent += read;
                upload.progress(sent, size);
            }
            out.flush();
            upload.complete();
        } catch (IOException e) {
            upload.fail(e.getMessage());
            throw e;
        }
    }
}
