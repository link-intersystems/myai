package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceCannotStartException;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class SwitchPlan {

    private final LlmServiceRepositoryPort services;
    private final LlmServiceTypes types;
    private final ContainerRuntimePort runtime;
    private final ExternalServiceActivationRepositoryPort activations;
    private final RouterSettingsRepositoryPort router;
    private final SwitchOperations operations;

    SwitchPlan(LlmServiceRepositoryPort services, LlmServiceTypes types, ContainerRuntimePort runtime,
            ExternalServiceActivationRepositoryPort activations, RouterSettingsRepositoryPort router, SwitchOperations operations) {
        this.services = Objects.requireNonNull(services, "services");
        this.types = Objects.requireNonNull(types, "types");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.router = Objects.requireNonNull(router, "router");
        this.operations = Objects.requireNonNull(operations, "operations");
    }

    List<SwitchStep> stepsTo(LlmProfile profile) {
        Objects.requireNonNull(profile, "profile");
        List<LlmService> byName = servicesByName();
        Set<LlmServiceId> running = runningServices();
        InactiveExternalServices inactive = activations.load();
        Stream<SwitchStep> freeing = byName.stream().filter(service -> !profile.contains(service.id()))
                .flatMap(service -> freeing(service, running, inactive).stream());
        Stream<SwitchStep> starting = byName.stream().filter(service -> profile.contains(service.id()))
                .flatMap(service -> starting(service, running, inactive).stream());
        return Stream.of(freeing, starting, Stream.of(routing(profile.routingStrategy()))).flatMap(steps -> steps).toList();
    }

    private Optional<SwitchStep> freeing(LlmService service, Set<LlmServiceId> running, InactiveExternalServices inactive) {
        if (isExternal(service)) {
            return Optional.of(service).filter(external -> inactive.isActive(external.id()))
                    .map(external -> new SwitchStep("Deactivate " + external.name(),
                            () -> operations.externalActivation().deactivate(external.id())));
        }
        return Optional.of(service).filter(managed -> running.contains(managed.id()))
                .map(managed -> new SwitchStep("Stop " + managed.name(), () -> operations.lifecycle().stop(managed.id())));
    }

    private Optional<SwitchStep> starting(LlmService service, Set<LlmServiceId> running, InactiveExternalServices inactive) {
        if (isExternal(service)) {
            return Optional.of(service).filter(external -> !inactive.isActive(external.id()))
                    .map(external -> new SwitchStep("Activate " + external.name(),
                            () -> operations.externalActivation().activate(external.id())));
        }
        return Optional.of(service).filter(managed -> !running.contains(managed.id()))
                .map(managed -> new SwitchStep("Start " + managed.name(), () -> start(managed)));
    }

    private void start(LlmService service) {
        StartOutcome outcome = operations.lifecycle().start(service.id(), ConflictResolution.START_ANYWAY);
        if (!(outcome instanceof StartOutcome.Started)) {
            throw new LlmServiceCannotStartException(service.name() + " conflicts with a running LLM service");
        }
    }

    private SwitchStep routing(Optional<RoutingStrategyId> strategy) {
        return strategy.map(id -> new SwitchStep("Activate the routing strategy " + strategyName(id),
                        () -> operations.routing().activate(id)))
                .orElseGet(() -> new SwitchStep("Deactivate the router", operations.routing()::deactivate));
    }

    private String strategyName(RoutingStrategyId id) {
        return router.load().find(id).map(strategy -> strategy.name().value()).orElse(id.value());
    }

    private boolean isExternal(LlmService service) {
        return types.isExternal(service.type());
    }

    private Set<LlmServiceId> runningServices() {
        return runtime.containers().stream().filter(ManagedContainer::isRunning).map(ManagedContainer::service)
                .collect(Collectors.toSet());
    }

    private List<LlmService> servicesByName() {
        return services.findAll().stream()
                .sorted(Comparator.comparing(service -> service.name().value().toLowerCase(Locale.ROOT)))
                .toList();
    }
}
