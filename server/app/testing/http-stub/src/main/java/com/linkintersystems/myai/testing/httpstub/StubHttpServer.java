package com.linkintersystems.myai.testing.httpstub;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class StubHttpServer implements AutoCloseable {

    private final ServerSocket socket;
    private final StubHandler handler;
    private final List<StubRequest> requests = new CopyOnWriteArrayList<>();

    public StubHttpServer(StubHandler handler) throws IOException {
        this.handler = Objects.requireNonNull(handler, "handler");
        this.socket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().name("stub-http-server").start(this::acceptConnections);
    }

    public URI address() {
        return URI.create("http://" + socket.getInetAddress().getHostAddress() + ":" + socket.getLocalPort());
    }

    public List<StubRequest> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private void acceptConnections() {
        while (!socket.isClosed()) {
            try {
                Socket connection = socket.accept();
                Thread.ofVirtual().start(() -> answer(connection));
            } catch (IOException closed) {
                return;
            }
        }
    }

    private void answer(Socket connection) {
        try (connection) {
            StubRequest request = read(new BufferedInputStream(connection.getInputStream()));
            requests.add(request);
            handler.handle(request).writeTo(connection.getOutputStream(), request.method().equals("HEAD"));
        } catch (IOException clientGaveUp) {
            return;
        }
    }

    private StubRequest read(InputStream input) throws IOException {
        String[] requestLine = line(input).split(" ");
        Map<String, String> headers = new HashMap<>();
        for (String line = line(input); !line.isEmpty(); line = line(input)) {
            int colon = line.indexOf(':');
            headers.put(line.substring(0, colon).strip().toLowerCase(), line.substring(colon + 1).strip());
        }
        int length = Integer.parseInt(headers.getOrDefault("content-length", "0"));
        return new StubRequest(requestLine[0], URI.create(requestLine[1]), headers, input.readNBytes(length));
    }

    private String line(InputStream input) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int next = input.read(); next != '\n'; next = input.read()) {
            if (next < 0) {
                throw new IOException("Connection closed in the request head");
            }
            line.write(next);
        }
        return line.toString(StandardCharsets.ISO_8859_1).stripTrailing();
    }
}
