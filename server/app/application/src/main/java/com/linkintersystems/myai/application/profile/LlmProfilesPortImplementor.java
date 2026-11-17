package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.profile.LlmProfileDraft;
import com.linkintersystems.myai.port.in.profile.LlmProfileNameTakenException;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfileStrategyOption;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.LlmProfileView;
import com.linkintersystems.myai.port.in.profile.LlmProfilesPort;
import com.linkintersystems.myai.port.in.profile.LlmProfilesView;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class LlmProfilesPortImplementor implements LlmProfilesPort {

    private static final LlmProfileId DRAFT = new LlmProfileId("draft");

    private final LlmProfileRepositoryPort profiles;
    private final LlmServiceRepositoryPort services;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final RouterSettingsRepositoryPort router;
    private final SwitchLlmProfilePort switcher;
    private final RoutingStrategyTypes strategyTypes;

    public LlmProfilesPortImplementor(LlmProfileRepositoryPort profiles, LlmServiceRepositoryPort services,
            LlmServiceTypes types, ListLlmDevicesPort devices, RouterSettingsRepositoryPort router, SwitchLlmProfilePort switcher,
            RoutingStrategyTypes strategyTypes) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.services = Objects.requireNonNull(services, "services");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.router = Objects.requireNonNull(router, "router");
        this.switcher = Objects.requireNonNull(switcher, "switcher");
        this.strategyTypes = Objects.requireNonNull(strategyTypes, "strategyTypes");
    }

    @Override
    public LlmProfilesView profiles() {
        LlmProfiles stored = profiles.load();
        ProfileServices members = profileServices();
        RouterSettings routing = router.load();
        List<LlmProfileView> views = stored.profiles().stream()
                .map(profile -> view(stored, profile, members, routing))
                .sorted(Comparator.comparing(view -> view.name().value().toLowerCase(Locale.ROOT)))
                .toList();
        return new LlmProfilesView(stored.enabled(), views, members.options(), strategyOptions(routing));
    }

    @Override
    public boolean enabled() {
        return profiles.load().enabled();
    }

    @Override
    public List<LlmProfileWarning> warnings(LlmProfileDraft draft) {
        Objects.requireNonNull(draft, "draft");
        return profileServices().warningsOf(profileOf(DRAFT, draft), router.load());
    }

    @Override
    public synchronized LlmProfileId create(LlmProfileDraft draft) {
        LlmProfile profile = profileOf(new LlmProfileId(UUID.randomUUID().toString()), draft);
        save(profile);
        return profile.id();
    }

    @Override
    public synchronized Optional<LlmProfileSwitch> edit(LlmProfileId id, LlmProfileDraft draft) {
        Objects.requireNonNull(draft, "draft");
        LlmProfile existing = require(id);
        boolean active = profiles.load().isActive(id);
        if (active) {
            requireNoSwitchInProgress();
        }
        save(existing.configured(draft.name(), draft.services(), draft.routingStrategy()));
        return active ? switcher.switchTo(Optional.of(id)) : Optional.empty();
    }

    @Override
    public synchronized void remove(LlmProfileId id) {
        require(id);
        profiles.save(profiles.load().without(id));
    }

    @Override
    public synchronized void enable(boolean enabled) {
        LlmProfiles stored = profiles.load();
        profiles.save(enabled ? stored.switchedOn() : stored.switchedOff());
    }

    private void requireNoSwitchInProgress() {
        switcher.inProgress().ifPresent(running -> {
            throw new SwitchInProgressException(running.profileName());
        });
    }

    private void save(LlmProfile profile) {
        requireMembers(profile);
        LlmProfiles stored = profiles.load();
        if (stored.isNameTakenByAnotherThan(profile.id(), profile.name())) {
            throw new LlmProfileNameTakenException(profile.name());
        }
        profiles.save(stored.with(profile));
    }

    private void requireMembers(LlmProfile profile) {
        profileServices().requireAll(profile.services());
        profile.routingStrategy().filter(strategy -> router.load().find(strategy).isEmpty()).ifPresent(missing -> {
            throw new RoutingStrategyNotFoundException(missing);
        });
    }

    private LlmProfile require(LlmProfileId id) {
        Objects.requireNonNull(id, "id");
        return profiles.load().find(id).orElseThrow(() -> new LlmProfileNotFoundException(id));
    }

    private LlmProfile profileOf(LlmProfileId id, LlmProfileDraft draft) {
        Objects.requireNonNull(draft, "draft");
        return new LlmProfile(id, draft.name(), draft.services(), draft.routingStrategy());
    }

    private LlmProfileView view(LlmProfiles stored, LlmProfile profile, ProfileServices members, RouterSettings routing) {
        return new LlmProfileView(profile.id(), profile.name(), members.membersOf(profile),
                profile.routingStrategy().flatMap(routing::find).map(this::strategyOption),
                stored.isActive(profile.id()), members.warningsOf(profile, routing));
    }

    private List<LlmProfileStrategyOption> strategyOptions(RouterSettings routing) {
        return routing.strategies().stream()
                .map(this::strategyOption)
                .sorted(Comparator.comparing(option -> option.name().value().toLowerCase(Locale.ROOT)))
                .toList();
    }

    private LlmProfileStrategyOption strategyOption(RoutingStrategyConfig strategy) {
        return new LlmProfileStrategyOption(strategy.id(), strategy.name());
    }

    private ProfileServices profileServices() {
        return new ProfileServices(services.findAll(), types, devices.devices(), strategyTypes);
    }
}
