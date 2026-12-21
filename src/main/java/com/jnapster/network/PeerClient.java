package com.jnapster.network;

import com.jnapster.model.Download;
import com.jnapster.model.Peer;
import com.jnapster.model.RemoteTrack;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class PeerClient {

    public String hello(String host, int port) throws IOException {
        try (Socket socket = open(host, port)) {
            Protocol.writeLine(socket.getOutputStream(), Protocol.HELLO);
            String reply = Protocol.readLine(socket.getInputStream());
            if (reply == null || !reply.startsWith(Protocol.MAGIC)) {
                throw new IOException("Not a JNapster peer");
            }
            String name = reply.substring(Protocol.MAGIC.length()).trim();
            return name.isEmpty() ? host : name;
        }
    }

    public List<RemoteTrack> search(Peer peer, String query) throws IOException {
        List<RemoteTrack> results = new ArrayList<>();
        try (Socket socket = open(peer.getHost(), peer.getPort())) {
            Protocol.writeLine(socket.getOutputStream(), Protocol.SEARCH + " " + Protocol.clean(query));
            InputStream in = new BufferedInputStream(socket.getInputStream());
            String line;
            while ((line = Protocol.readLine(in)) != null && !line.equals(Protocol.END)) {
                String[] f = line.split(Protocol.SEP, -1);
                if (f.length == 6 && f[0].equals(Protocol.RESULT)) {
                    try {
                        results.add(new RemoteTrack(peer, f[1], f[2], f[3], f[4], Long.parseLong(f[5])));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return results;
    }

    public Path download(Download download, Path folder) throws IOException {
        RemoteTrack track = download.getTrack();
        Files.createDirectories(folder);
        Path target = uniqueTarget(folder, safeName(track.fileName()));
        Path partial = target.resolveSibling(target.getFileName() + ".part");
        try (Socket socket = open(track.peer().getHost(), track.peer().getPort())) {
            socket.setSoTimeout(30000);
            OutputStream out = socket.getOutputStream();
            Protocol.writeLine(out, Protocol.GET + " " + track.id());
            InputStream in = new BufferedInputStream(socket.getInputStream());
            String header = Protocol.readLine(in);
            if (header == null || !header.startsWith(Protocol.OK)) {
                throw new IOException(header == null ? "No response" : header);
            }
            long size = Long.parseLong(header.substring(Protocol.OK.length()).trim());
            try (OutputStream file = Files.newOutputStream(partial)) {
                byte[] buffer = new byte[64 * 1024];
                long received = 0;
                int read;
                while (received < size && (read = in.read(buffer, 0, (int) Math.min(buffer.length, size - received))) != -1) {
                    file.write(buffer, 0, read);
                    received += read;
                    download.update(size == 0 ? 1 : (double) received / size, "Downloading");
                }
                if (received < size) {
                    throw new IOException("Connection closed early");
                }
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException | NumberFormatException e) {
            Files.deleteIfExists(partial);
            throw e instanceof IOException io ? io : new IOException(e.getMessage());
        }
    }

    private Socket open(String host, int port) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), Protocol.TIMEOUT_MS);
        socket.setSoTimeout(Protocol.TIMEOUT_MS);
        return socket;
    }

    private static String safeName(String name) {
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return cleaned.isEmpty() ? "track" : cleaned;
    }

    private static Path uniqueTarget(Path folder, String name) {
        Path target = folder.resolve(name);
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int n = 1;
        while (Files.exists(target)) {
            target = folder.resolve(base + " (" + n++ + ")" + ext);
        }
        return target;
    }
}
