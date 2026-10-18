package com.linkintersystems.dashboard;

import org.springframework.stereotype.Component;

import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Links models to their page on ollama.com, but only pages a HEAD request has confirmed. Custom local models
 * (e.g. {@code qwen3.6-128k}) have no page, so they stay unlinked. Checks run in the background and are cached,
 * so a dashboard refresh never waits for ollama.com.
 */
@Component
public class OllamaLibraryLinks {
    private static final Pattern MODEL_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:/-]{0,199}");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final Duration FOUND_RETENTION = Duration.ofDays(1);
    private static final Duration MISSING_RETENTION = Duration.ofMinutes(10);

    private final URI base;
    private final HttpClient client;
    private final Map<String, Check> checks = new ConcurrentHashMap<>();

    public OllamaLibraryLinks() {
        this(URI.create("https://ollama.com/"));
    }

    OllamaLibraryLinks(URI base) {
        this.base = base;
        this.client = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(ProxySelector.getDefault())
                .build();
    }

    /**
     * The model's ollama.com page if a HEAD request to it succeeded, otherwise {@code null}.
     * The first call for a model only starts the check; later calls see its result.
     */
    public String url(String model) {
        if (model == null || !MODEL_NAME.matcher(model).matches()) return null;
        var url = base.resolve((model.contains("/") ? "" : "library/") + model);
        var check = checks.compute(model, (name, old) -> old == null || old.expired() ? start(url) : old);
        return check.found() ? url.toString() : null;
    }

    private Check start(URI url) {
        var request = HttpRequest.newBuilder(url).timeout(TIMEOUT)
                .method("HEAD", HttpRequest.BodyPublishers.noBody()).build();
        var result = client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .handle((response, failure) -> failure == null && response.statusCode() / 100 == 2);
        return new Check(result, Instant.now());
    }

    private record Check(CompletableFuture<Boolean> result, Instant startedAt) {
        boolean found() {
            return result.getNow(false);
        }

        boolean expired() {
            if (!result.isDone()) return false;
            var retention = found() ? FOUND_RETENTION : MISSING_RETENTION;
            return startedAt.plus(retention).isBefore(Instant.now());
        }
    }
}
