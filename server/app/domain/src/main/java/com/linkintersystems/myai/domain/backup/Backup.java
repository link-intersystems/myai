package com.linkintersystems.myai.domain.backup;

import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public record Backup(List<LlmService> services, Map<LlmServiceId, Map<String, String>> secrets, RouterSettings routing,
        List<BackupUser> users, InactiveExternalServices inactiveExternalServices, List<LlmProfile> profiles) {

    public Backup {
        services = List.copyOf(Objects.requireNonNull(services, "services"));
        secrets = Map.copyOf(Objects.requireNonNull(secrets, "secrets")).entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Map.copyOf(entry.getValue())));
        Objects.requireNonNull(routing, "routing");
        users = List.copyOf(Objects.requireNonNull(users, "users"));
        Objects.requireNonNull(inactiveExternalServices, "inactiveExternalServices");
        profiles = List.copyOf(Objects.requireNonNull(profiles, "profiles"));
        if (profiles.stream().map(LlmProfile::id).distinct().count() != profiles.size()) {
            throw new UnreadableBackupException("The backup lists an LLM profile twice");
        }
        if (profiles.stream().map(profile -> profile.name().value().toLowerCase(Locale.ROOT)).distinct().count() != profiles.size()) {
            throw new UnreadableBackupException("The backup lists two LLM profiles with the same name");
        }
        if (users.stream().map(BackupUser::name).distinct().count() != users.size()) {
            throw new UnreadableBackupException("The backup lists a user twice");
        }
        Set<LlmServiceId> ids = services.stream().map(LlmService::id).collect(Collectors.toSet());
        if (ids.size() != services.size()) {
            throw new UnreadableBackupException("The backup lists an LLM service twice");
        }
        if (!ids.containsAll(secrets.keySet())) {
            throw new UnreadableBackupException("The backup has secrets of an LLM service it does not list");
        }
        if (!ids.containsAll(inactiveExternalServices.services())) {
            throw new UnreadableBackupException("The backup deactivates an LLM service it does not list");
        }
    }

    public boolean hasSecrets() {
        return !secrets.isEmpty();
    }

    public List<RoutingStrategyConfig> strategies() {
        return routing.strategies();
    }
}
