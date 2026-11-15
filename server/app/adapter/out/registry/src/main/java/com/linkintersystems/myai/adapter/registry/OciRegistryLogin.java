package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.Locale;
import java.util.Objects;

final class OciRegistryLogin {

    private static final int UNAUTHORIZED = 401;
    private static final String BASIC_SCHEME = "basic";

    private final LoginRequests requests;
    private final ObjectMapper json;

    OciRegistryLogin(LoginRequests requests, ObjectMapper json) {
        this.requests = Objects.requireNonNull(requests, "requests");
        this.json = Objects.requireNonNull(json, "json");
    }

    RegistryLoginResult login(URI registryApi, RegistryCredential credential) {
        URI base = registryApi.resolve("/v2/");
        HttpResponse<String> anonymous = requests.get(base);
        if (anonymous.statusCode() != UNAUTHORIZED) {
            return answers().of(anonymous);
        }
        String challenge = anonymous.headers().firstValue("WWW-Authenticate").orElse("");
        BearerChallenge bearer = new BearerChallenge(challenge);
        if (bearer.isBearer()) {
            return loginWithToken(base, bearer, credential);
        }
        if (isBasic(challenge)) {
            return answers().of(requests.get(base, new BasicAuthorization(credential).header()));
        }
        return answers().unexpected(anonymous);
    }

    private RegistryLoginResult loginWithToken(URI base, BearerChallenge bearer, RegistryCredential credential) {
        HttpResponse<String> tokenAnswer = requests.get(bearer.tokenAddress(), new BasicAuthorization(credential).header());
        if (!answers().isSuccessful(tokenAnswer)) {
            return answers().of(tokenAnswer);
        }
        return answers().of(requests.get(base, "Bearer " + tokenOf(tokenAnswer)));
    }

    private String tokenOf(HttpResponse<String> answer) {
        JsonNode body = body(answer);
        JsonNode token = body.hasNonNull("token") ? body.get("token") : body.path("access_token");
        if (!token.isTextual() || token.asText().isBlank()) {
            throw new LoginUnreachableException("no token from " + answer.uri().getAuthority());
        }
        return token.asText();
    }

    private JsonNode body(HttpResponse<String> answer) {
        try {
            return json.readTree(answer.body());
        } catch (IOException e) {
            throw new LoginUnreachableException("unreadable token answer from " + answer.uri().getAuthority());
        }
    }

    private boolean isBasic(String challenge) {
        return challenge.trim().toLowerCase(Locale.ROOT).startsWith(BASIC_SCHEME);
    }

    private LoginAnswers answers() {
        return new LoginAnswers();
    }
}
