package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.service.ServiceStateChanges;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPort;
import java.util.Objects;

public final class ModelManagerStateChanges implements ServiceStateChanges {

    private final ModelQueues queues;
    private final ModelManagerSwitchRepositoryPort switches;

    public ModelManagerStateChanges(ModelQueues queues, ModelManagerSwitchRepositoryPort switches) {
        this.queues = Objects.requireNonNull(queues, "queues");
        this.switches = Objects.requireNonNull(switches, "switches");
    }

    @Override
    public void changing(LlmServiceId service) {
        queues.existing(service).ifPresent(ModelQueue::pause);
    }

    @Override
    public void changed(LlmServiceId service) {
        queues.existing(service).ifPresent(ModelQueue::resume);
    }

    @Override
    public void removing(LlmServiceId service) {
        queues.remove(service);
        switches.save(switches.load().switchedOn(service));
    }
}
