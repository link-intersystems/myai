package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.domain.backup.Backup;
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

    BackupNames(List<LlmService> current, RouterSettings restoredRouting) {
        this.current = List.copyOf(Objects.requireNonNull(current, "current"));
        this.restoredRouting = Objects.requireNonNull(restoredRouting, "restoredRouting");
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
