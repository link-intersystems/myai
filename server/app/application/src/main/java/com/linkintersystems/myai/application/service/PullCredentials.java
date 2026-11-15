package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import java.util.Objects;
import java.util.Optional;

final class PullCredentials {

    private final RegistryCredentialStorePort store;

    PullCredentials(RegistryCredentialStorePort store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    Optional<RegistryCredential> of(String image) {
        Objects.requireNonNull(image, "image");
        try {
            return store.load().forRegistry(new ImageReference(image).repository());
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
