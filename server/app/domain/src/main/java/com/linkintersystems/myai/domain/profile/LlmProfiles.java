package com.linkintersystems.myai.domain.profile;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LlmProfiles(List<LlmProfile> profiles, Optional<LlmProfileId> activeProfile, boolean enabled) {

    public static final LlmProfiles NONE = new LlmProfiles(List.of(), Optional.empty(), true);

    public LlmProfiles {
        profiles = List.copyOf(Objects.requireNonNull(profiles, "profiles"));
        Objects.requireNonNull(activeProfile, "activeProfile");
        requireUniqueIds(profiles);
        requireUniqueNames(profiles);
        requireExistingActiveProfile(profiles, activeProfile);
    }

    public Optional<LlmProfile> find(LlmProfileId id) {
        return profiles.stream().filter(profile -> profile.id().equals(id)).findFirst();
    }

    public Optional<LlmProfile> active() {
        return activeProfile.flatMap(this::find);
    }

    public boolean isActive(LlmProfileId id) {
        return activeProfile.filter(id::equals).isPresent();
    }

    public boolean isNameTakenByAnotherThan(LlmProfileId id, LlmProfileName name) {
        return profiles.stream().anyMatch(profile -> !profile.id().equals(id) && profile.name().sameAs(name));
    }

    public LlmProfiles with(LlmProfile profile) {
        Objects.requireNonNull(profile, "profile");
        List<LlmProfile> changed = new ArrayList<>(profiles);
        changed.replaceAll(existing -> existing.id().equals(profile.id()) ? profile : existing);
        if (find(profile.id()).isEmpty()) {
            changed.add(profile);
        }
        return new LlmProfiles(changed, activeProfile, enabled);
    }

    public LlmProfiles without(LlmProfileId id) {
        Objects.requireNonNull(id, "id");
        List<LlmProfile> remaining = profiles.stream().filter(profile -> !profile.id().equals(id)).toList();
        return new LlmProfiles(remaining, activeProfile.filter(active -> !active.equals(id)), enabled);
    }

    public LlmProfiles withoutService(LlmServiceId service) {
        Objects.requireNonNull(service, "service");
        return new LlmProfiles(profiles.stream().map(profile -> profile.withoutService(service)).toList(), activeProfile, enabled);
    }

    public LlmProfiles withoutStrategy(RoutingStrategyId strategy) {
        Objects.requireNonNull(strategy, "strategy");
        return new LlmProfiles(profiles.stream().map(profile -> profile.withoutStrategy(strategy)).toList(), activeProfile, enabled);
    }

    public LlmProfiles activated(LlmProfileId id) {
        return new LlmProfiles(profiles, Optional.of(Objects.requireNonNull(id, "id")), enabled);
    }

    public LlmProfiles ended() {
        return new LlmProfiles(profiles, Optional.empty(), enabled);
    }

    public LlmProfiles switchedOn() {
        return new LlmProfiles(profiles, activeProfile, true);
    }

    public LlmProfiles switchedOff() {
        return new LlmProfiles(profiles, Optional.empty(), false);
    }

    private void requireUniqueIds(List<LlmProfile> profiles) {
        if (profiles.stream().map(LlmProfile::id).distinct().count() != profiles.size()) {
            throw new IllegalArgumentException("LLM profile ids must be unique");
        }
    }

    private void requireUniqueNames(List<LlmProfile> profiles) {
        for (int i = 0; i < profiles.size(); i++) {
            for (int j = i + 1; j < profiles.size(); j++) {
                if (profiles.get(i).name().sameAs(profiles.get(j).name())) {
                    throw new IllegalArgumentException("Two LLM profiles are named " + profiles.get(j).name());
                }
            }
        }
    }

    private void requireExistingActiveProfile(List<LlmProfile> profiles, Optional<LlmProfileId> activeProfile) {
        if (activeProfile.filter(active -> profiles.stream().noneMatch(profile -> profile.id().equals(active))).isPresent()) {
            throw new IllegalArgumentException("The active LLM profile " + activeProfile.get() + " does not exist");
        }
    }
}
