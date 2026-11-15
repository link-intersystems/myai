package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.model.AuthConfig;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import java.util.Objects;

final class PullAuthentication {

    private static final String DOCKER_HUB_ADDRESS = "https://index.docker.io/v1/";

    private final RegistryCredential credential;

    PullAuthentication(RegistryCredential credential) {
        this.credential = Objects.requireNonNull(credential, "credential");
    }

    AuthConfig authConfig() {
        return new AuthConfig().withUsername(credential.userName()).withPassword(credential.secret().reveal())
                .withRegistryAddress(registryAddress());
    }

    String registryAddress() {
        return credential.registry().isDockerHub() ? DOCKER_HUB_ADDRESS : credential.registry().value();
    }
}
