package com.jnapster.network;

import com.jnapster.library.LibraryService;
import com.jnapster.model.Track;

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
import java.util.function.Supplier;

public final class PeerServer {

    private final LibraryService library;
    private final Supplier<String> userName;
    private final ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
        Thread t = new Thread(r, "peer-server");
        t.setDaemon(true);
        return t;
    });
    private ServerSocket server;

    public PeerServer(LibraryService library, Supplier<String> userName) {
        this.library = library;
        this.userName = userName;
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
                case Protocol.SEARCH -> sendResults(out, argument);
                case Protocol.GET -> sendFile(out, argument.trim());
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

    private void sendFile(OutputStream out, String id) throws IOException {
        Optional<Track> track = library.findById(id);
        if (track.isEmpty() || !Files.isRegularFile(track.get().file())) {
            Protocol.writeLine(out, Protocol.ERR + " not found");
            return;
        }
        long size = Files.size(track.get().file());
        Protocol.writeLine(out, Protocol.OK + " " + size);
        Files.copy(track.get().file(), out);
    }
}
