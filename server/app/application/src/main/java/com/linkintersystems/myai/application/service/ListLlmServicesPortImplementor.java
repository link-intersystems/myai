package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ListLlmServicesPortImplementor implements ListLlmServicesPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;

    public ListLlmServicesPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
    }

    @Override
    public List<LlmServiceSummary> services() {
        List<LlmDevice> found = devices.devices();
        return repository.findAll().stream()
                .map(service -> summary(service, found))
                .sorted(Comparator.comparing(summary -> summary.name().value().toLowerCase()))
                .toList();
    }

    private LlmServiceSummary summary(LlmService service, List<LlmDevice> found) {
        return new LlmServiceSummary(service.id(), service.name(), service.type(),
                types.find(service.type()).map(type -> type.type().displayName()),
                service.devices().hasMissingDevices(found));
    }
}
