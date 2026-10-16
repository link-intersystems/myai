package com.linkintersystems.router;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for the myai app and the Ollama servers: answers stubbed requests and records what it got. */
class FakeServer {
    record Answer(int status, String body) {
    }

    record Call(String method, String uri, Map<String, List<String>> headers, String body) {
        String header(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase(name))
                    .map(e -> e.getValue().getFirst())
                    .findFirst().orElse(null);
        }
    }

    private final HttpServer server;
    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final List<Call> calls = new CopyOnWriteArrayList<>();

    FakeServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", this::handle);
        server.start();
    }

    String url(String prefix) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + prefix;
    }

    /** Answers {@code method uri} (with query, if any) with this status and body; unstubbed requests get 599. */
    void stub(String method, String uri, int status, String body) {
        answers.put(method + " " + uri, new Answer(status, body));
    }

    void stub(String method, String uri, String json) {
        stub(method, uri, 200, json);
    }

    void reset() {
        answers.clear();
        calls.clear();
    }

    List<Call> calls(String method, String uri) {
        return calls.stream().filter(c -> c.method().equals(method) && c.uri().equals(uri)).toList();
    }

    Call last(String method, String uri) {
        var matching = calls(method, uri);
        if (matching.isEmpty()) throw new AssertionError("no " + method + " " + uri);
        return matching.getLast();
    }

    private void handle(HttpExchange exchange) throws IOException {
        var uri = exchange.getRequestURI().toString();
        var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        calls.add(new Call(exchange.getRequestMethod(), uri, Map.copyOf(exchange.getRequestHeaders()), body));

        var answer = answers.getOrDefault(exchange.getRequestMethod() + " " + uri, new Answer(599, "not stubbed"));
        var bytes = answer.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(answer.status(), bytes.length == 0 ? -1 : bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
