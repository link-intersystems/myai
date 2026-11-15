package com.linkintersystems.myai.adapter.http;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class JdkServiceHttpPortImplementor implements ServiceHttpPort {

    private final Duration requestTimeout;

    public JdkServiceHttpPortImplementor(Duration requestTimeout) {
        this.requestTimeout = Objects.requireNonNull(requestTimeout, "requestTimeout");
    }

    @Override
    public HttpResult send(String method, URI uri, Map<String, String> headers, Optional<String> json) {
        HttpRequest request = request(uri, headers).timeout(requestTimeout).method(method, body(json)).build();
        return call(uri, client -> {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new HttpResult(response.statusCode(), response.body());
        });
    }

    @Override
    public HttpResult stream(URI uri, Map<String, String> headers, String json, Predicate<String> lines) {
        HttpRequest request = request(uri, headers).POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return call(uri, client -> {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                return new HttpResult(response.statusCode(), lastLineRead(reader, lines));
            }
        });
    }

    private String lastLineRead(BufferedReader reader, Predicate<String> lines) throws IOException {
        String last = "";
        for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            last = line;
            if (!lines.test(line)) {
                break;
            }
        }
        return last;
    }

    private HttpRequest.Builder request(URI uri, Map<String, String> headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).header("Content-Type", "application/json");
        headers.forEach(request::header);
        return request;
    }

    private HttpRequest.BodyPublisher body(Optional<String> json) {
        return json.map(HttpRequest.BodyPublishers::ofString).orElseGet(HttpRequest.BodyPublishers::noBody);
    }

    private HttpClient client() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    private HttpResult call(URI uri, HttpCall call) {
        try (HttpClient client = client()) {
            return call.run(client);
        } catch (IOException e) {
            throw new ServiceUnavailableException("Cannot reach " + uri + ": " + reason(e), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("Interrupted while calling " + uri, e);
        }
    }

    private String reason(IOException e) {
        return switch (e) {
            case ConnectException ignored -> "connection refused, the service is not listening yet";
            case HttpConnectTimeoutException ignored -> "no connection within 5 seconds";
            case HttpTimeoutException ignored -> "no answer in time";
            default -> Optional.ofNullable(e.getMessage()).orElse(e.getClass().getSimpleName());
        };
    }

    private interface HttpCall {

        HttpResult run(HttpClient client) throws IOException, InterruptedException;
    }
}
