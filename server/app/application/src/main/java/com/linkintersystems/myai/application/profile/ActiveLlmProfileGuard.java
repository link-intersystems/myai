package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ActiveLlmProfileGuard {

    private final SwitchLlmProfilePort switcher;
    private final LlmProfileRepositoryPort profiles;

    public ActiveLlmProfileGuard(SwitchLlmProfilePort switcher, LlmProfileRepositoryPort profiles) {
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
        requireNoSwitchInProgress();
        T result = change.get();
        if (changed.test(result)) {
            endActiveProfile();
        }
        return result;
    }

    private void requireNoSwitchInProgress() {
        switcher.inProgress().ifPresent(running -> {
            throw new SwitchInProgressException(running.profileName());
        });
    }

    private synchronized void endActiveProfile() {
        LlmProfiles stored = profiles.load();
        if (stored.activeProfile().isPresent()) {
            profiles.save(stored.ended());
        }
    }
}
