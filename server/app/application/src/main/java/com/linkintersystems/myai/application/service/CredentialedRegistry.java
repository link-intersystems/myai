package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import java.util.List;
import java.util.Objects;

final class CredentialedRegistry {

    private final ImageRegistryPort registry;
    private final RegistryCredentialStorePort credentials;

    CredentialedRegistry(ImageRegistryPort registry, RegistryCredentialStorePort credentials) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.credentials = Objects.requireNonNull(credentials, "credentials");
    }

    List<RegistryTag> tags(ImageRepository repository) {
        return registry.tags(repository, credentials.load().forRegistry(repository));
    }

    ImageDigest digest(ImageRepository repository, String tag) {
        return registry.digest(repository, tag, credentials.load().forRegistry(repository));
    }
}
