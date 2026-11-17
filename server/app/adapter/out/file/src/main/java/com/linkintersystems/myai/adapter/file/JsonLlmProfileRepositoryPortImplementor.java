package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class JsonLlmProfileRepositoryPortImplementor implements LlmProfileRepositoryPort {

    private static final String FILE_NAME = "llm-profiles.json";

    private final Path dataDirectory;

    public JsonLlmProfileRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized LlmProfiles load() {
        return file().read().map(StoredLlmProfiles::toDomain).orElse(LlmProfiles.NONE);
    }

    @Override
    public synchronized void save(LlmProfiles profiles) {
        Objects.requireNonNull(profiles, "profiles");
        file().write(stored(profiles));
    }

    private StoredLlmProfiles stored(LlmProfiles profiles) {
        List<StoredLlmProfile> stored = profiles.profiles().stream()
                .map(profile -> new StoredLlmProfile(profile.id().value(), profile.name().value(),
                        profile.services().stream().map(LlmServiceId::value).sorted().toList(),
                        profile.routingStrategy().map(RoutingStrategyId::value).orElse(null)))
                .toList();
        return new StoredLlmProfiles(profiles.enabled(), profiles.activeProfile().map(LlmProfileId::value).orElse(null), stored);
    }

    private JsonFile<StoredLlmProfiles> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record StoredLlmProfiles(Boolean enabled, String activeProfile, List<StoredLlmProfile> profiles) {

        LlmProfiles toDomain() {
            List<LlmProfile> configured = profiles == null ? List.of() : profiles.stream().map(StoredLlmProfile::toDomain).toList();
            Optional<LlmProfileId> active = Optional.ofNullable(activeProfile).map(LlmProfileId::new)
                    .filter(id -> configured.stream().anyMatch(profile -> profile.id().equals(id)));
            return new LlmProfiles(configured, active, enabled == null || enabled);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record StoredLlmProfile(String id, String name, List<String> services, String routingStrategy) {

        LlmProfile toDomain() {
            return new LlmProfile(new LlmProfileId(id), new LlmProfileName(name),
                    services == null ? Set.of() : services.stream().map(LlmServiceId::new).collect(Collectors.toSet()),
                    Optional.ofNullable(routingStrategy).map(RoutingStrategyId::new));
        }
    }
}
