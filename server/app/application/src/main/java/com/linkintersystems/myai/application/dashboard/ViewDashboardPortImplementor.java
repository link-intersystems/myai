package com.linkintersystems.myai.application.dashboard;

import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.port.in.dashboard.DashboardView;
import com.linkintersystems.myai.port.in.dashboard.DeviceCard;
import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ViewDashboardPortImplementor implements ViewDashboardPort {

    private final ListLlmServicesPort services;
    private final ServicePanelPort panels;
    private final ListLlmDevicesPort devices;
    private final DeviceMetricsPort metrics;
    private final DeviceHistories histories;

    public ViewDashboardPortImplementor(ListLlmServicesPort services, ServicePanelPort panels, ListLlmDevicesPort devices,
            DeviceMetricsPort metrics, DeviceHistories histories) {
        this.services = Objects.requireNonNull(services, "services");
        this.panels = Objects.requireNonNull(panels, "panels");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.histories = Objects.requireNonNull(histories, "histories");
    }

    @Override
    public DashboardView dashboard() {
        List<DeviceMetrics> measured = metrics.read();
        List<DeviceCard> deviceCards = devices.devices().stream().map(device -> card(device, measured)).toList();
        List<ServiceCard> serviceCards = services.services().stream()
                .map(service -> new ServiceCard(service, service.isUnknownType() ? Optional.empty() : panels.panel(service.id()),
                        assigned(service, deviceCards)))
                .toList();
        return new DashboardView(serviceCards, deviceCards);
    }

    private List<DeviceCard> assigned(LlmServiceSummary service, List<DeviceCard> deviceCards) {
        return deviceCards.stream().filter(card -> service.devices().devices().contains(card.device().id())).toList();
    }

    private DeviceCard card(LlmDevice device, List<DeviceMetrics> measured) {
        return new DeviceCard(device, measured.stream().filter(metrics -> metrics.device().equals(device.id())).findFirst(),
                histories.of(device.id()));
    }
}
