package com.linkintersystems.myai.port.in.dashboard;

import java.util.List;
import java.util.Objects;

public record DashboardView(List<ServiceCard> services, List<DeviceCard> devices) {

    public DashboardView {
        services = List.copyOf(Objects.requireNonNull(services, "services"));
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
    }
}
