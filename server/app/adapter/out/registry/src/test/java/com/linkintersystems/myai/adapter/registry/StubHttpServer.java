package com.linkintersystems.myai.adapter.registry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

final class StubHttpServer implements AutoCloseable {

    private final ServerSocket socket;
    private final Function<StubRequest, StubResponse> handler;

    StubHttpServer(Function<StubRequest, StubResponse> handler) throws IOException {
        this.handler = Objects.requireNonNull(handler, "handler");
        this.socket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(this::acceptConnections);
    }

    URI address() {
        return URI.create("http://localhost:" + socket.getLocalPort());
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
            BufferedReader input = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.ISO_8859_1));
            StubRequest request = read(input);
            write(handler.apply(request), request.method().equals("HEAD"), connection.getOutputStream());
        } catch (IOException clientGaveUp) {
            return;
        }
    }

    private StubRequest read(BufferedReader input) throws IOException {
        String[] requestLine = Objects.requireNonNull(input.readLine(), "request line").split(" ");
        Map<String, String> headers = new HashMap<>();
        for (String line = input.readLine(); line != null && !line.isEmpty(); line = input.readLine()) {
            int colon = line.indexOf(':');
            headers.put(line.substring(0, colon).strip().toLowerCase(), line.substring(colon + 1).strip());
        }
        return new StubRequest(requestLine[0], URI.create(requestLine[1]), headers);
    }

    private void write(StubResponse response, boolean headOnly, OutputStream output) throws IOException {
        byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
        StringBuilder head = new StringBuilder("HTTP/1.1 ").append(response.status()).append(" Stub\r\n");
        response.headers().forEach((name, value) -> head.append(name).append(": ").append(value).append("\r\n"));
        head.append("Content-Length: ").append(body.length).append("\r\nConnection: close\r\n\r\n");
        output.write(head.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (!headOnly) {
            output.write(body);
        }
        output.flush();
    }
}
