package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.port.out.registry.RegistryRateLimitedException;
import com.linkintersystems.myai.port.out.registry.RegistryRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryTimeoutException;
import com.linkintersystems.myai.port.out.registry.RegistryUnreachableException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

final class RegistryRequests {

    private static final int UNAUTHORIZED = 401;
    private static final int TOO_MANY_REQUESTS = 429;
    private static final String USER_AGENT = "myai";

    private final HttpClient client;
    private final Duration timeout;
    private final Clock clock;
    private final ObjectMapper json;

    RegistryRequests(HttpClient client, Duration timeout, Clock clock, ObjectMapper json) {
        this.client = Objects.requireNonNull(client, "client");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.json = Objects.requireNonNull(json, "json");
    }

    RegistryAnswer get(URI address, Optional<String> token, String... headers) {
        return send("GET", address, token, headers);
    }

    RegistryAnswer head(URI address, Optional<String> token, String... headers) {
        return send("HEAD", address, token, headers);
    }

    JsonNode body(RegistryAnswer answer) {
        try {
            return json.readTree(answer.response().body());
        } catch (IOException e) {
            throw new RegistryRejectedException("Unreadable registry answer from " + answer.response().uri(), answer.response().statusCode());
        }
    }

    private RegistryAnswer send(String method, URI address, Optional<String> token, String... headers) {
        HttpResponse<String> response = exchange(request(method, address, token, headers));
        BearerChallenge challenge = new BearerChallenge(response.headers().firstValue("WWW-Authenticate").orElse(""));
        if (response.statusCode() == UNAUTHORIZED && token.isEmpty() && challenge.isBearer()) {
            Optional<String> anonymousToken = Optional.of(anonymousToken(challenge));
            return new RegistryAnswer(successful(exchange(request(method, address, anonymousToken, headers))), anonymousToken);
        }
        return new RegistryAnswer(successful(response), token);
    }

    private String anonymousToken(BearerChallenge challenge) {
        RegistryAnswer answer = new RegistryAnswer(successful(exchange(request("GET", challenge.tokenAddress(), Optional.empty()))), Optional.empty());
        JsonNode body = body(answer);
        JsonNode token = body.hasNonNull("token") ? body.get("token") : body.path("access_token");
        if (!token.isTextual() || token.asText().isBlank()) {
            throw new RegistryRejectedException("No token from " + answer.response().uri(), answer.response().statusCode());
        }
        return token.asText();
    }

    private HttpRequest request(String method, URI address, Optional<String> token, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(address).timeout(timeout).header("User-Agent", USER_AGENT)
                .method(method, HttpRequest.BodyPublishers.noBody());
        token.ifPresent(value -> request.header("Authorization", "Bearer " + value));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return request.build();
    }

    private HttpResponse<String> exchange(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new RegistryTimeoutException("No answer from " + request.uri() + " within " + timeout, e);
        } catch (IOException e) {
            throw new RegistryUnreachableException("Cannot reach " + request.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegistryUnreachableException("Interrupted while calling " + request.uri(), e);
        }
    }

    private HttpResponse<String> successful(HttpResponse<String> response) {
        int status = response.statusCode();
        if (status == TOO_MANY_REQUESTS) {
            RetryAfter retryAfter = new RetryAfter(response.headers().firstValue("Retry-After"));
            throw new RegistryRateLimitedException("Rate-limited by " + response.uri().getHost(), retryAfter.retryAt(clock));
        }
        if (status < 200 || status >= 300) {
            throw new RegistryRejectedException("Status " + status + " from " + response.uri(), status);
        }
        return response;
    }
}
