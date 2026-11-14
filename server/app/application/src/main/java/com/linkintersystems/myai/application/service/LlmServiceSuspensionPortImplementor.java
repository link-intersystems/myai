package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.LlmServiceRunFailure;
import com.linkintersystems.myai.port.in.service.LlmServiceRunReport;
import com.linkintersystems.myai.port.in.service.LlmServiceSuspensionPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class LlmServiceSuspensionPortImplementor implements LlmServiceSuspensionPort {

    private final LlmServiceBindingSettingsPort settings;
    private final LlmServiceRunStatePort runState;
    private final LlmServiceRepositoryPort repository;
    private final LlmServiceLifecyclePort lifecycle;
    private final ContainerRuntimePort runtime;

    public LlmServiceSuspensionPortImplementor(LlmServiceBindingSettingsPort settings, LlmServiceRunStatePort runState,
            LlmServiceRepositoryPort repository, LlmServiceLifecyclePort lifecycle, ContainerRuntimePort runtime) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.runState = Objects.requireNonNull(runState, "runState");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    @Override
    public LlmServiceRunReport resume() {
        if (!settings.bound()) {
            return nothingDone();
        }
        forgetRemovedServices();
        List<ManagedContainer> containers = runtime.containers();
        List<LlmServiceRunOutcome> outcomes = runState.running().stream()
                .filter(service -> !isRunning(service, containers))
                .map(this::start)
                .toList();
        return reportOf(outcomes);
    }

    @Override
    public LlmServiceRunReport suspend() {
        if (!settings.bound()) {
            return nothingDone();
        }
        List<LlmServiceRunOutcome> outcomes = runtime.containers().parallelStream()
                .filter(ManagedContainer::isRunning)
                .map(this::stop)
                .toList();
        return reportOf(outcomes);
    }

    private void forgetRemovedServices() {
        runState.running().stream()
                .filter(service -> repository.find(service).isEmpty())
                .forEach(runState::markStopped);
    }

    private boolean isRunning(LlmServiceId service, List<ManagedContainer> containers) {
        return new ServiceContainers(runtime).of(service, containers).filter(ManagedContainer::isRunning).isPresent();
    }

    private LlmServiceRunOutcome start(LlmServiceId service) {
        try {
            lifecycle.start(service, ConflictResolution.START_ANYWAY);
            return new LlmServiceRunOutcome(service, Optional.empty());
        } catch (RuntimeException e) {
            return new LlmServiceRunOutcome(service, Optional.of(reasonOf(e)));
        }
    }

    private LlmServiceRunOutcome stop(ManagedContainer container) {
        try {
            runtime.stop(container);
            return new LlmServiceRunOutcome(container.service(), Optional.empty());
        } catch (RuntimeException e) {
            return new LlmServiceRunOutcome(container.service(), Optional.of(reasonOf(e)));
        }
    }

    private String reasonOf(RuntimeException e) {
        return Objects.requireNonNullElse(e.getMessage(), e.getClass().getSimpleName());
    }

    private LlmServiceRunReport reportOf(List<LlmServiceRunOutcome> outcomes) {
        List<LlmServiceId> succeeded = outcomes.stream()
                .filter(outcome -> outcome.failure().isEmpty())
                .map(LlmServiceRunOutcome::service)
                .toList();
        List<LlmServiceRunFailure> failed = outcomes.stream()
                .flatMap(outcome -> outcome.failure().map(reason -> new LlmServiceRunFailure(outcome.service(), reason)).stream())
                .toList();
        return new LlmServiceRunReport(succeeded, failed);
    }

    private LlmServiceRunReport nothingDone() {
        return new LlmServiceRunReport(List.of(), List.of());
    }

    private record LlmServiceRunOutcome(LlmServiceId service, Optional<String> failure) {

        private LlmServiceRunOutcome {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(failure, "failure");
        }
    }
}
