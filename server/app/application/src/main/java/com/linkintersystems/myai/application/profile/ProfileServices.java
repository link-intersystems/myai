package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.domain.device.AssignedDevice;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import com.linkintersystems.myai.domain.profile.LlmProfileWarnings;
import com.linkintersystems.myai.domain.profile.RoutingStrategyReferences;
import com.linkintersystems.myai.domain.profile.RoutingTarget;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.profile.LlmProfileServiceOption;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

final class ProfileServices {

    private final List<LlmService> services;
    private final LlmServiceTypes types;
    private final List<LlmDevice> found;
    private final RoutingStrategyTypes strategyTypes;

    ProfileServices(List<LlmService> services, LlmServiceTypes types, List<LlmDevice> found, RoutingStrategyTypes strategyTypes) {
        this.services = List.copyOf(Objects.requireNonNull(services, "services"));
        this.types = Objects.requireNonNull(types, "types");
        this.found = List.copyOf(Objects.requireNonNull(found, "found"));
        this.strategyTypes = Objects.requireNonNull(strategyTypes, "strategyTypes");
    }

    List<LlmProfileServiceOption> options() {
        return byName(services).stream().map(this::option).toList();
    }

    List<LlmProfileServiceOption> membersOf(LlmProfile profile) {
        return byName(services.stream().filter(service -> profile.contains(service.id())).toList()).stream()
                .map(this::option).toList();
    }

    List<LlmProfileWarning> warningsOf(LlmProfile profile, RouterSettings routing) {
        List<LlmService> managed = services.stream().filter(service -> !isExternal(service)).toList();
        Optional<RoutingStrategyReferences> references = profile.routingStrategy().flatMap(routing::find).map(this::referencesOf);
        return new LlmProfileWarnings(found).of(profile, managed, references);
    }

    private RoutingStrategyReferences referencesOf(RoutingStrategyConfig strategy) {
        List<RoutingTarget> targets = strategyTypes.referencedServices(strategy).stream().map(this::targetOf).toList();
        return new RoutingStrategyReferences(strategy.name(), targets);
    }

    private RoutingTarget targetOf(String segment) {
        List<LlmService> byId = services.stream().filter(service -> service.id().value().equals(segment)).toList();
        return new RoutingTarget(byId.isEmpty() ? sharing(segment) : byId);
    }

    private List<LlmService> sharing(String urlName) {
        return services.stream().filter(service -> service.urlName().isPresent())
                .filter(service -> service.urlSegment().equals(urlName)).toList();
    }

    void requireAll(Collection<LlmServiceId> ids) {
        ids.stream().filter(id -> services.stream().noneMatch(service -> service.id().equals(id))).findFirst()
                .ifPresent(missing -> {
                    throw new LlmServiceNotFoundException(missing);
                });
    }

    private LlmProfileServiceOption option(LlmService service) {
        List<String> devices = service.devices().resolveAgainst(found).stream().map(AssignedDevice::label).toList();
        return new LlmProfileServiceOption(service.id(), service.name(), isExternal(service), devices);
    }

    private boolean isExternal(LlmService service) {
        return types.isExternal(service.type());
    }

    private List<LlmService> byName(List<LlmService> unsorted) {
        return unsorted.stream().sorted(Comparator.comparing(service -> service.name().value().toLowerCase(Locale.ROOT))).toList();
    }
}
