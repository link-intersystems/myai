package com.linkintersystems.myai.application.dashboard;

import com.linkintersystems.myai.application.service.OnlineFirstServiceOrder;
import com.linkintersystems.myai.port.in.dashboard.DashboardView;
import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import com.linkintersystems.myai.port.in.device.DeviceCard;
import com.linkintersystems.myai.port.in.device.ViewLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.in.throughput.ViewThroughputPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ViewDashboardPortImplementor implements ViewDashboardPort {

    private final ListLlmServicesPort services;
    private final ServicePanelPort panels;
    private final ViewLlmDevicesPort devices;
    private final ViewThroughputPort throughput;

    public ViewDashboardPortImplementor(ListLlmServicesPort services, ServicePanelPort panels, ViewLlmDevicesPort devices,
            ViewThroughputPort throughput) {
        this.services = Objects.requireNonNull(services, "services");
        this.panels = Objects.requireNonNull(panels, "panels");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.throughput = Objects.requireNonNull(throughput, "throughput");
    }

    @Override
    public DashboardView dashboard() {
        List<DeviceCard> deviceCards = devices.deviceCards();
        return new DashboardView(services.services().stream().sorted(new OnlineFirstServiceOrder())
                .map(service -> card(service, deviceCards)).toList());
    }

    private ServiceCard card(LlmServiceSummary service, List<DeviceCard> deviceCards) {
        return new ServiceCard(service, summaryOf(service), devicesAssignedTo(service, deviceCards),
                throughput.throughputOf(service.id()));
    }

    private Optional<String> summaryOf(LlmServiceSummary service) {
        return service.isUnknownType() ? Optional.empty() : panels.summary(service.id());
    }

    private List<DeviceCard> devicesAssignedTo(LlmServiceSummary service, List<DeviceCard> deviceCards) {
        return deviceCards.stream().filter(card -> service.devices().includes(card.device().id())).toList();
    }
}
