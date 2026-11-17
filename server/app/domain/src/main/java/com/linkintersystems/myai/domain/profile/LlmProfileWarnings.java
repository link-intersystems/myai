package com.linkintersystems.myai.domain.profile;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.AssignedDevice;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public final class LlmProfileWarnings {

    private final Collection<LlmDevice> found;

    public LlmProfileWarnings(Collection<LlmDevice> found) {
        this.found = List.copyOf(Objects.requireNonNull(found, "found"));
    }

    public List<LlmProfileWarning> of(LlmProfile profile, Collection<LlmService> managedServices,
            Optional<RoutingStrategyReferences> strategy) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(managedServices, "managedServices");
        Objects.requireNonNull(strategy, "strategy");
        List<LlmProfileWarning> warnings = new ArrayList<>(deviceConflicts(managedMembers(profile, managedServices)));
        strategy.ifPresent(references -> warnings.addAll(servicesOutside(profile, references)));
        return List.copyOf(warnings);
    }

    private List<LlmService> managedMembers(LlmProfile profile, Collection<LlmService> managedServices) {
        return managedServices.stream()
                .filter(service -> profile.contains(service.id()))
                .sorted(Comparator.comparing(service -> service.name().value().toLowerCase(Locale.ROOT)))
                .toList();
    }

    private List<LlmProfileWarning> deviceConflicts(List<LlmService> members) {
        List<LlmProfileWarning> warnings = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            for (int j = i + 1; j < members.size(); j++) {
                LlmService first = members.get(i);
                LlmService second = members.get(j);
                DeviceAssignment shared = new DeviceAssignment(first.devices().sharedWith(second.devices()));
                if (!shared.devices().isEmpty()) {
                    warnings.add(new LlmProfileWarning(first.name() + " and " + second.name() + " share " + labels(shared)));
                }
            }
        }
        return warnings;
    }

    private List<LlmProfileWarning> servicesOutside(LlmProfile profile, RoutingStrategyReferences references) {
        return references.targets().stream()
                .filter(target -> !target.reachesAnyOf(profile))
                .flatMap(target -> target.services().stream())
                .distinct()
                .sorted(Comparator.comparing(service -> service.name().value().toLowerCase(Locale.ROOT)))
                .map(service -> new LlmProfileWarning(references.strategy() + " sends requests to " + service.name()
                        + ", which is not in this profile"))
                .toList();
    }

    private String labels(DeviceAssignment devices) {
        return devices.resolveAgainst(found).stream().map(AssignedDevice::label).collect(Collectors.joining(", "));
    }
}
