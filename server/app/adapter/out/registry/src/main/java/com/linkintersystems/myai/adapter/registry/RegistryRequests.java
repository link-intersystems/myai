package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.port.out.registry.RegistryLoginRejectedException;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class RegistryRequests {

    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int TOO_MANY_REQUESTS = 429;
    private static final String USER_AGENT = "myai";
    private static final String BASIC_SCHEME = "basic";

    private final HttpClient client;
    private final Duration timeout;
    private final Clock clock;
    private final ObjectMapper json;
    private final Optional<RegistryCredential> credential;

    RegistryRequests(HttpClient client, Duration timeout, Clock clock, ObjectMapper json, Optional<RegistryCredential> credential) {
        this.client = Objects.requireNonNull(client, "client");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.json = Objects.requireNonNull(json, "json");
        this.credential = Objects.requireNonNull(credential, "credential");
    }

    RegistryAnswer get(URI address, Optional<String> token, String... headers) {
        return send("GET", address, token, headers);
    }

    RegistryAnswer head(URI address, Optional<String> token, String... headers) {
        return send("HEAD", address, token, headers);
    }

    Optional<String> dockerHubToken(URI hubApi) {
        return credential.map(login -> dockerHubTokenOf(hubApi, login));
    }

    JsonNode body(RegistryAnswer answer) {
        try {
            return json.readTree(answer.response().body());
        } catch (IOException e) {
            throw new RegistryRejectedException("Unreadable registry answer from " + answer.response().uri(), answer.response().statusCode());
        }
    }

    private RegistryAnswer send(String method, URI address, Optional<String> token, String... headers) {
        HttpResponse<String> response = exchange(request(method, address, token.map(this::bearer), headers));
        if (response.statusCode() != UNAUTHORIZED) {
            return new RegistryAnswer(successful(response), token);
        }
        String challengeHeader = response.headers().firstValue("WWW-Authenticate").orElse("");
        BearerChallenge challenge = new BearerChallenge(challengeHeader);
        if (token.isEmpty() && challenge.isBearer()) {
            Optional<String> fetched = Optional.of(tokenFor(challenge));
            return new RegistryAnswer(successful(exchange(request(method, address, fetched.map(this::bearer), headers))), fetched);
        }
        if (credential.isPresent() && isBasic(challengeHeader)) {
            return new RegistryAnswer(successful(loggedIn(exchange(request(method, address, Optional.of(basic()), headers)))), token);
        }
        return new RegistryAnswer(successful(response), token);
    }

    private String tokenFor(BearerChallenge challenge) {
        HttpResponse<String> response = loggedIn(exchange(request("GET", challenge.tokenAddress(), credential.map(login -> basic()))));
        return textOf(new RegistryAnswer(successful(response), Optional.empty()), "token", "access_token");
    }

    private String dockerHubTokenOf(URI hubApi, RegistryCredential login) {
        HttpRequest request = builder(hubApi.resolve("/v2/auth/token")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(hubLogin(login))).build();
        HttpResponse<String> response = exchange(request);
        if (response.statusCode() == UNAUTHORIZED || response.statusCode() == FORBIDDEN) {
            throw new RegistryLoginRejectedException(login.registry());
        }
        return textOf(new RegistryAnswer(successful(response), Optional.empty()), "access_token", "token");
    }

    private String hubLogin(RegistryCredential login) {
        try {
            return json.writeValueAsString(Map.of("identifier", login.userName(), "secret", login.secret().reveal()));
        } catch (JsonProcessingException e) {
            throw new RegistryRejectedException("Cannot write the Docker Hub login", 0);
        }
    }

    private String textOf(RegistryAnswer answer, String field, String alternative) {
        JsonNode body = body(answer);
        JsonNode value = body.hasNonNull(field) ? body.get(field) : body.path(alternative);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new RegistryRejectedException("No token from " + answer.response().uri(), answer.response().statusCode());
        }
        return value.asText();
    }

    private HttpResponse<String> loggedIn(HttpResponse<String> response) {
        if (credential.isPresent() && response.statusCode() == UNAUTHORIZED) {
            throw new RegistryLoginRejectedException(credential.get().registry());
        }
        return response;
    }

    private boolean isBasic(String challengeHeader) {
        return challengeHeader.trim().toLowerCase(Locale.ROOT).startsWith(BASIC_SCHEME);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String basic() {
        return new BasicAuthorization(credential.orElseThrow()).header();
    }

    private HttpRequest request(String method, URI address, Optional<String> authorization, String... headers) {
        HttpRequest.Builder request = builder(address).method(method, HttpRequest.BodyPublishers.noBody());
        authorization.ifPresent(value -> request.header("Authorization", value));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return request.build();
    }

    private HttpRequest.Builder builder(URI address) {
        return HttpRequest.newBuilder(address).timeout(timeout).header("User-Agent", USER_AGENT);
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
