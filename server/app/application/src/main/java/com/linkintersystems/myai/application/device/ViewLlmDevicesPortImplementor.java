package com.linkintersystems.myai.application.device;

import com.linkintersystems.myai.application.service.OnlineFirstServiceOrder;
import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.port.in.device.DeviceCard;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.device.ViewLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ViewLlmDevicesPortImplementor implements ViewLlmDevicesPort {

    private final ListLlmDevicesPort devices;
    private final DeviceMetricsPort metrics;
    private final DeviceHistories histories;
    private final ListLlmServicesPort services;

    public ViewLlmDevicesPortImplementor(ListLlmDevicesPort devices, DeviceMetricsPort metrics, DeviceHistories histories,
            ListLlmServicesPort services) {
        this.devices = Objects.requireNonNull(devices, "devices");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.histories = Objects.requireNonNull(histories, "histories");
        this.services = Objects.requireNonNull(services, "services");
    }

    @Override
    public List<DeviceCard> deviceCards() {
        List<DeviceMetrics> measured = metrics.read();
        List<LlmServiceSummary> allServices = services.services();
        return devices.devices().stream().map(device -> card(device, measured, allServices)).toList();
    }

    private DeviceCard card(LlmDevice device, List<DeviceMetrics> measured, List<LlmServiceSummary> allServices) {
        return new DeviceCard(device, metricsOf(device, measured), histories.of(device.id()), servicesAssignedTo(device, allServices));
    }

    private Optional<DeviceMetrics> metricsOf(LlmDevice device, List<DeviceMetrics> measured) {
        return measured.stream().filter(metrics -> metrics.device().equals(device.id())).findFirst();
    }

    private List<LlmServiceSummary> servicesAssignedTo(LlmDevice device, List<LlmServiceSummary> allServices) {
        return allServices.stream().filter(service -> service.devices().includes(device.id()))
                .sorted(new OnlineFirstServiceOrder()).toList();
    }
}
