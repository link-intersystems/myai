package com.linkintersystems.myai.application.registry;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.port.in.registry.SaveRegistryCredentialResult;
import java.util.Objects;
import java.util.Optional;

final class RegistryCredentialForm {

    private final String registry;
    private final String userName;
    private final String secret;

    RegistryCredentialForm(String registry, String userName, String secret) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.userName = Objects.requireNonNull(userName, "userName");
        this.secret = Objects.requireNonNull(secret, "secret");
    }

    Optional<SaveRegistryCredentialResult.Invalid> invalid() {
        return invalidRegistry().or(this::invalidUserName).or(this::invalidSecret);
    }

    private Optional<SaveRegistryCredentialResult.Invalid> invalidRegistry() {
        try {
            new RegistryHost(registry);
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.of(new SaveRegistryCredentialResult.Invalid("registry", e.getMessage()));
        }
    }

    private Optional<SaveRegistryCredentialResult.Invalid> invalidUserName() {
        return userName.isBlank() ? Optional.of(new SaveRegistryCredentialResult.Invalid("userName", "Enter the user name"))
                : Optional.empty();
    }

    private Optional<SaveRegistryCredentialResult.Invalid> invalidSecret() {
        return secret.isEmpty() ? Optional.of(new SaveRegistryCredentialResult.Invalid("secret", "Enter the password or access token"))
                : Optional.empty();
    }
}
