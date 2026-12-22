package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.domain.modelmanager.ModelManagerSwitches;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchView;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPort;
import java.util.List;
import java.util.Objects;

public final class ModelManagerSwitchPortImplementor implements ModelManagerSwitchPort {

    private final ModelManagedServices services;
    private final ModelManagerSwitchRepositoryPort switches;
    private final ModelQueues queues;

    public ModelManagerSwitchPortImplementor(ModelManagedServices services, ModelManagerSwitchRepositoryPort switches,
            ModelQueues queues) {
        this.services = Objects.requireNonNull(services, "services");
        this.switches = Objects.requireNonNull(switches, "switches");
        this.queues = Objects.requireNonNull(queues, "queues");
    }

    @Override
    public List<ModelManagerSwitchView> switches() {
        ModelManagerSwitches current = switches.load();
        return services.all().stream()
                .map(managed -> new ModelManagerSwitchView(managed.service().id(), managed.service().name(),
                        current.isOn(managed.service().id())))
                .toList();
    }

    @Override
    public boolean supports(LlmServiceId service) {
        return services.find(service).isPresent();
    }

    @Override
    public boolean isOn(LlmServiceId service) {
        return supports(service) && switches.load().isOn(service);
    }

    @Override
    public void switchOn(LlmServiceId service) {
        switches.save(switches.load().switchedOn(service));
    }

    @Override
    public void switchOff(LlmServiceId service) {
        switches.save(switches.load().switchedOff(service));
        queues.existing(service).ifPresent(ModelQueue::cancelAll);
    }
}
