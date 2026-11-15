package com.linkintersystems.myai.adapter.registry;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Objects;

final class LoginRequests {

    private static final String USER_AGENT = "myai";
    private static final int TOO_MANY_REQUESTS = 429;

    private final HttpClient client;
    private final Duration timeout;

    LoginRequests(HttpClient client, Duration timeout) {
        this.client = Objects.requireNonNull(client, "client");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    HttpResponse<String> get(URI address, String authorization) {
        return exchange(request(address, authorization).GET().build());
    }

    HttpResponse<String> get(URI address) {
        return exchange(builder(address).GET().build());
    }

    HttpResponse<String> postJson(URI address, String body) {
        return exchange(builder(address).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private HttpRequest.Builder request(URI address, String authorization) {
        return builder(address).header("Authorization", authorization);
    }

    private HttpRequest.Builder builder(URI address) {
        return HttpRequest.newBuilder(address).timeout(timeout).header("User-Agent", USER_AGENT);
    }

    private HttpResponse<String> exchange(HttpRequest request) {
        HttpResponse<String> response = sent(request);
        if (response.statusCode() == TOO_MANY_REQUESTS) {
            throw new LoginUnreachableException("rate-limited by " + request.uri().getAuthority() + ", try again later");
        }
        return response;
    }

    private HttpResponse<String> sent(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new LoginUnreachableException("no answer from " + request.uri().getAuthority() + " within " + timeout);
        } catch (IOException e) {
            throw new LoginUnreachableException("cannot reach " + request.uri().getAuthority());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LoginUnreachableException("interrupted while calling " + request.uri().getAuthority());
        }
    }
}
