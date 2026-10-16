package com.linkintersystems.router;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Sends a request to an Ollama server and streams its answer back to the client as it arrives, so
 * server-sent events reach the client token by token. Runs on a virtual thread per request, so blocking
 * here is cheap and long generations need no async timeout.
 */
@Component
public class Upstream {
    private static final Logger log = LoggerFactory.getLogger(Upstream.class);

    private final ObjectMapper mapper;
    private final HttpClient client;

    public Upstream(ObjectMapper mapper) {
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    public void forward(String method, String url, Map<String, String> headers, byte[] body,
                        HttpServletResponse response) throws IOException {
        var builder = HttpRequest.newBuilder(URI.create(url)).method(method, body.length == 0
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(body));
        headers.forEach(builder::header);

        HttpResponse<InputStream> upstream;
        try {
            upstream = client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Errors.write(response, mapper, 502, "upstream_error", "interrupted");
            return;
        } catch (Exception e) {
            log.warn("OLLAMA CONNECTION ERROR: {}", e.toString());
            Errors.write(response, mapper, 502, "upstream_error", String.valueOf(e.getMessage()));
            return;
        }

        try (var input = upstream.body()) {
            if (upstream.statusCode() >= 400) {
                var error = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                log.warn("OLLAMA ERROR status={} url={} body={}", upstream.statusCode(), url, error);
                Errors.write(response, mapper, upstream.statusCode(), "ollama_error", error);
                return;
            }

            response.setStatus(upstream.statusCode());
            upstream.headers().firstValue("content-type").ifPresent(response::setContentType);
            var output = response.getOutputStream();
            var buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                output.flush();
            }
        }
    }
}
