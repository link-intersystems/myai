package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.port.in.backup.BackupRejectedException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

final class BackupNames {

    private final List<LlmService> current;
    private final RouterSettings restoredRouting;
    private final List<LlmProfile> currentProfiles;

    BackupNames(List<LlmService> current, RouterSettings restoredRouting, List<LlmProfile> currentProfiles) {
        this.current = List.copyOf(Objects.requireNonNull(current, "current"));
        this.restoredRouting = Objects.requireNonNull(restoredRouting, "restoredRouting");
        this.currentProfiles = List.copyOf(Objects.requireNonNull(currentProfiles, "currentProfiles"));
    }

    void requireUniqueAfter(Backup backup) {
        Stream<LlmService> kept = current.stream()
                .filter(service -> backup.services().stream().noneMatch(imported -> imported.id().equals(service.id())));
        Stream<String> serviceNames = Stream.concat(kept, backup.services().stream()).map(service -> service.name().value());
        duplicateOf(serviceNames).ifPresent(name -> {
            throw rejected("LLM service", name);
        });
        duplicateOf(restoredRouting.strategies().stream().map(RoutingStrategyConfig::name).map(name -> name.value()))
                .ifPresent(name -> {
                    throw rejected("routing strategy", name);
                });
        duplicateOf(profileNamesAfter(backup)).ifPresent(name -> {
            throw rejected("LLM profile", name);
        });
    }

    private Stream<String> profileNamesAfter(Backup backup) {
        Stream<LlmProfile> kept = currentProfiles.stream()
                .filter(profile -> backup.profiles().stream().noneMatch(imported -> imported.id().equals(profile.id())));
        return Stream.concat(kept, backup.profiles().stream()).map(profile -> profile.name().value());
    }

    private Optional<String> duplicateOf(Stream<String> names) {
        Set<String> seen = new HashSet<>();
        return names.filter(name -> !seen.add(name.toLowerCase(Locale.ROOT))).findFirst();
    }

    private BackupRejectedException rejected(String kind, String name) {
        return new BackupRejectedException("Nothing was imported: two " + kind + "s would be named " + name
                + " (names must be unique); rename one first", null);
    }
}
