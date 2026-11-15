package com.linkintersystems.myai.adapter.registry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import java.net.URI;
import java.util.Map;
import java.util.Objects;

final class DockerHubLogin {

    private final LoginRequests requests;
    private final ObjectMapper json;

    DockerHubLogin(LoginRequests requests, ObjectMapper json) {
        this.requests = Objects.requireNonNull(requests, "requests");
        this.json = Objects.requireNonNull(json, "json");
    }

    RegistryLoginResult login(URI hubApi, RegistryCredential credential) {
        return new LoginAnswers().of(requests.postJson(hubApi.resolve("/v2/auth/token"), tokenRequest(credential)));
    }

    private String tokenRequest(RegistryCredential credential) {
        try {
            return json.writeValueAsString(Map.of("identifier", credential.userName(), "secret", credential.secret().reveal()));
        } catch (JsonProcessingException e) {
            throw new LoginUnreachableException("cannot write the Docker Hub login");
        }
    }
}
