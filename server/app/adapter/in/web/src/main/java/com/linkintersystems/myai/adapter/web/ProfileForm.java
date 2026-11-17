package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.profile.LlmProfilesView;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ProfileForm(Optional<String> id, String name, List<String> services, String strategy) {

    public ProfileForm {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        services = List.copyOf(Objects.requireNonNull(services, "services"));
        Objects.requireNonNull(strategy, "strategy");
    }

    public boolean isNew() {
        return id.isEmpty();
    }

    public String action() {
        return id.map(profile -> ProfilesController.PATH + "/" + profile).orElse(ProfilesController.PATH);
    }

    public boolean edits(String profile) {
        return id.filter(profile::equals).isPresent();
    }

    public boolean appliesOnSave(LlmProfilesView profiles) {
        Objects.requireNonNull(profiles, "profiles");
        return profiles.profiles().stream().anyMatch(profile -> profile.active() && edits(profile.id().value()));
    }

    public boolean includes(String service) {
        return services.contains(service);
    }
}
