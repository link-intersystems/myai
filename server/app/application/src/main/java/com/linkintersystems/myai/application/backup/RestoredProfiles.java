package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

final class RestoredProfiles {

    private final LlmProfiles current;

    RestoredProfiles(LlmProfiles current) {
        this.current = Objects.requireNonNull(current, "current");
    }

    LlmProfiles with(Backup backup) {
        Objects.requireNonNull(backup, "backup");
        LlmProfiles merged = current.ended();
        for (LlmProfile profile : backup.profiles()) {
            merged = merged.with(withoutMembersMissingFrom(backup, profile));
        }
        return merged;
    }

    private LlmProfile withoutMembersMissingFrom(Backup backup, LlmProfile profile) {
        Set<LlmServiceId> listedServices = backup.services().stream().map(LlmService::id).collect(Collectors.toSet());
        Set<RoutingStrategyId> listedStrategies = backup.strategies().stream().map(RoutingStrategyConfig::id).collect(Collectors.toSet());
        LlmProfile kept = profile;
        for (LlmServiceId service : profile.services()) {
            if (!listedServices.contains(service)) {
                kept = kept.withoutService(service);
            }
        }
        return profile.routingStrategy().filter(strategy -> !listedStrategies.contains(strategy)).map(kept::withoutStrategy)
                .orElse(kept);
    }
}
