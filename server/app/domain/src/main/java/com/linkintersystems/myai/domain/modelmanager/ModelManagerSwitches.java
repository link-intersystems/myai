package com.linkintersystems.myai.domain.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public record ModelManagerSwitches(Set<LlmServiceId> switchedOff) {

    public static final ModelManagerSwitches ALL_ON = new ModelManagerSwitches(Set.of());

    public ModelManagerSwitches {
        switchedOff = Set.copyOf(Objects.requireNonNull(switchedOff, "switchedOff"));
    }

    public boolean isOn(LlmServiceId service) {
        return !switchedOff.contains(Objects.requireNonNull(service, "service"));
    }

    public ModelManagerSwitches switchedOn(LlmServiceId service) {
        Set<LlmServiceId> off = new HashSet<>(switchedOff);
        off.remove(Objects.requireNonNull(service, "service"));
        return new ModelManagerSwitches(off);
    }

    public ModelManagerSwitches switchedOff(LlmServiceId service) {
        Set<LlmServiceId> off = new HashSet<>(switchedOff);
        off.add(Objects.requireNonNull(service, "service"));
        return new ModelManagerSwitches(off);
    }
}
