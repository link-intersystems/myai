package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryCredentials;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public final class JsonRegistryCredentialStorePortImplementor implements RegistryCredentialStorePort {

    private static final String DIRECTORY = "secrets";
    private static final String FILE_NAME = "registry-credentials.json";

    private final Path dataDirectory;

    public JsonRegistryCredentialStorePortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized RegistryCredentials load() {
        return file().read().map(stored -> new RegistryCredentials(stored.stream().map(this::credentialOf).toList()))
                .orElse(RegistryCredentials.NONE);
    }

    @Override
    public synchronized void save(RegistryCredentials credentials) {
        Objects.requireNonNull(credentials, "credentials");
        directory().create();
        file().write(credentials.all().stream().map(this::storedOf).toList());
    }

    private RegistryCredential credentialOf(StoredCredential stored) {
        return new RegistryCredential(new RegistryHost(stored.registry()), stored.userName(), new Secret(stored.secret()),
                Instant.parse(stored.savedAt()));
    }

    private StoredCredential storedOf(RegistryCredential credential) {
        return new StoredCredential(credential.registry().value(), credential.userName(), credential.secret().reveal(),
                credential.savedAt().toString());
    }

    private OwnerOnlyDirectory directory() {
        return new OwnerOnlyDirectory(dataDirectory.resolve(DIRECTORY));
    }

    private JsonFile<List<StoredCredential>> file() {
        OwnerOnlyDirectory directory = directory();
        return new JsonFile<>(directory.resolve(FILE_NAME), new TypeReference<>() {
        }, directory.fileAttribute());
    }

    private record StoredCredential(String registry, String userName, String secret, String savedAt) {
    }
}
