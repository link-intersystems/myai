package com.linkintersystems.myai.port.out.modelmanager;

import com.linkintersystems.myai.domain.modelmanager.ModelManagerSwitches;
import java.util.Objects;

public class ModelManagerSwitchRepositoryPortMock implements ModelManagerSwitchRepositoryPort {

    private ModelManagerSwitches switches = ModelManagerSwitches.ALL_ON;

    @Override
    public synchronized ModelManagerSwitches load() {
        return switches;
    }

    @Override
    public synchronized void save(ModelManagerSwitches switches) {
        this.switches = Objects.requireNonNull(switches, "switches");
    }
}
