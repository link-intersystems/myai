package com.linkintersystems.myai.domain.registry;

import com.linkintersystems.myai.domain.image.ImageRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RegistryCredentials(List<RegistryCredential> all) {

    public static final RegistryCredentials NONE = new RegistryCredentials(List.of());

    public RegistryCredentials {
        all = List.copyOf(Objects.requireNonNull(all, "all"));
        if (all.stream().map(RegistryCredential::registry).distinct().count() != all.size()) {
            throw new IllegalArgumentException("At most one registry credential per registry");
        }
    }

    public Optional<RegistryCredential> forRegistry(ImageRepository repository) {
        return forRegistry(new RegistryHost(repository));
    }

    public Optional<RegistryCredential> forRegistry(RegistryHost registry) {
        Objects.requireNonNull(registry, "registry");
        return all.stream().filter(credential -> credential.registry().equals(registry)).findFirst();
    }

    public RegistryCredentials with(RegistryCredential credential) {
        Objects.requireNonNull(credential, "credential");
        List<RegistryCredential> credentials = new ArrayList<>(without(credential.registry()).all());
        credentials.add(credential);
        return new RegistryCredentials(credentials);
    }

    public RegistryCredentials without(RegistryHost registry) {
        Objects.requireNonNull(registry, "registry");
        return new RegistryCredentials(all.stream().filter(credential -> !credential.registry().equals(registry)).toList());
    }

    public List<RegistryCredentialSummary> summaries() {
        return all.stream().map(RegistryCredential::summary).sorted(Comparator.comparing(RegistryCredentialSummary::registry)).toList();
    }
}
