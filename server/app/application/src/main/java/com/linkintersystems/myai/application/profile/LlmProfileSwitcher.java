package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfiles;
import com.linkintersystems.myai.port.in.profile.LlmProfileChoice;
import com.linkintersystems.myai.port.in.profile.LlmProfileChoices;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchId;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchStep;
import com.linkintersystems.myai.port.in.profile.LlmProfilesSwitchedOffException;
import com.linkintersystems.myai.port.in.profile.ManualChangeInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.UnaryOperator;

public final class LlmProfileSwitcher implements SwitchLlmProfilePort {

    private final LlmProfileRepositoryPort profiles;
    private final LlmServiceRepositoryPort services;
    private final LlmServiceTypes types;
    private final ContainerRuntimePort runtime;
    private final ExternalServiceActivationRepositoryPort activations;
    private final RouterSettingsRepositoryPort router;
    private final SwitchOperations operations;
    private final Executor background;
    private LlmProfileSwitch last;
    private int manualChanges;

    public LlmProfileSwitcher(LlmProfileRepositoryPort profiles, LlmServiceRepositoryPort services, LlmServiceTypes types,
            ContainerRuntimePort runtime, ExternalServiceActivationRepositoryPort activations, RouterSettingsRepositoryPort router,
            SwitchOperations operations, Executor background) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.services = Objects.requireNonNull(services, "services");
        this.types = Objects.requireNonNull(types, "types");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.router = Objects.requireNonNull(router, "router");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.background = Objects.requireNonNull(background, "background");
    }

    @Override
    public synchronized Optional<LlmProfileSwitch> switchTo(Optional<LlmProfileId> profile) {
        Objects.requireNonNull(profile, "profile");
        requireNoSwitchInProgress();
        requireNoManualChangeInProgress();
        LlmProfiles stored = profiles.load();
        if (!stored.enabled()) {
            throw new LlmProfilesSwitchedOffException();
        }
        if (profile.isEmpty()) {
            profiles.save(stored.ended());
            return Optional.empty();
        }
        LlmProfile target = stored.find(profile.get()).orElseThrow(() -> new LlmProfileNotFoundException(profile.get()));
        List<SwitchStep> steps = new SwitchPlan(services, types, runtime, activations, router, operations).stepsTo(target);
        profiles.save(stored.activated(target.id()));
        start(target, steps);
        return Optional.of(last);
    }

    synchronized void beginManualChange() {
        requireNoSwitchInProgress();
        manualChanges++;
    }

    synchronized void endManualChange() {
        manualChanges--;
    }

    @Override
    public synchronized Optional<LlmProfileSwitch> progress() {
        return Optional.ofNullable(last);
    }

    @Override
    public synchronized Optional<LlmProfileSwitch> inProgress() {
        return progress().filter(LlmProfileSwitch::running);
    }

    @Override
    public LlmProfileChoices choices() {
        LlmProfiles stored = profiles.load();
        List<LlmProfileChoice> choices = stored.profiles().stream()
                .map(profile -> new LlmProfileChoice(profile.id(), profile.name(), stored.isActive(profile.id())))
                .sorted(Comparator.comparing(choice -> choice.name().value().toLowerCase(Locale.ROOT)))
                .toList();
        return new LlmProfileChoices(stored.enabled(), choices);
    }

    private void requireNoSwitchInProgress() {
        inProgress().ifPresent(running -> {
            throw new SwitchInProgressException(running.profileName());
        });
    }

    private void requireNoManualChangeInProgress() {
        if (manualChanges > 0) {
            throw new ManualChangeInProgressException();
        }
    }

    private void start(LlmProfile target, List<SwitchStep> steps) {
        LlmProfileSwitchId id = new LlmProfileSwitchId(UUID.randomUUID().toString());
        last = new LlmProfileSwitch(id, target.id(), target.name(),
                steps.stream().map(step -> new LlmProfileSwitchStep(step.description())).toList());
        try {
            background.execute(() -> run(id, steps));
        } catch (RuntimeException e) {
            failUnfinished(id, reasonOf(e));
        }
    }

    private void run(LlmProfileSwitchId id, List<SwitchStep> steps) {
        try {
            for (int index = 0; index < steps.size(); index++) {
                record(id, index, LlmProfileSwitchStep::running);
                Optional<String> failure = failureOf(steps.get(index));
                record(id, index, step -> failure.map(step::failed).orElseGet(step::done));
            }
        } finally {
            failUnfinished(id, "The switch stopped before this step finished");
        }
    }

    private Optional<String> failureOf(SwitchStep step) {
        try {
            step.action().run();
            return Optional.empty();
        } catch (Throwable e) {
            return Optional.of(reasonOf(e));
        }
    }

    private String reasonOf(Throwable failure) {
        return Objects.requireNonNullElse(failure.getMessage(), failure.getClass().getSimpleName());
    }

    private synchronized void failUnfinished(LlmProfileSwitchId id, String reason) {
        if (last != null && last.id().equals(id)) {
            for (int index = 0; index < last.steps().size(); index++) {
                record(id, index, step -> step.isFinished() ? step : step.failed(reason));
            }
        }
    }

    private synchronized void record(LlmProfileSwitchId id, int index, UnaryOperator<LlmProfileSwitchStep> change) {
        if (last != null && last.id().equals(id)) {
            last = last.withStep(index, change);
        }
    }
}
