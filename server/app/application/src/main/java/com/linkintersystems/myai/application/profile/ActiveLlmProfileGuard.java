package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ActiveLlmProfileGuard {

    private final LlmProfileSwitcher switcher;
    private final LlmProfileRepositoryPort profiles;

    public ActiveLlmProfileGuard(LlmProfileSwitcher switcher, LlmProfileRepositoryPort profiles) {
        this.switcher = Objects.requireNonNull(switcher, "switcher");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    void manualChange(Runnable change) {
        Objects.requireNonNull(change, "change");
        manualChange(() -> {
            change.run();
            return true;
        }, Boolean::booleanValue);
    }

    <T> T manualChange(Supplier<T> change, Predicate<T> changed) {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(changed, "changed");
        switcher.beginManualChange();
        try {
            Optional<LlmProfileId> activeBefore = profiles.load().activeProfile();
            T result = change.get();
            if (changed.test(result)) {
                activeBefore.ifPresent(this::endIfStillActive);
            }
            return result;
        } finally {
            switcher.endManualChange();
        }
    }

    private synchronized void endIfStillActive(LlmProfileId activeBefore) {
        LlmProfiles stored = profiles.load();
        if (stored.isActive(activeBefore)) {
            profiles.save(stored.ended());
        }
    }
}
