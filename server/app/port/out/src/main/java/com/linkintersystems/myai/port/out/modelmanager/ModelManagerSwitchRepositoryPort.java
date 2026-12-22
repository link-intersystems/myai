package com.linkintersystems.myai.port.out.modelmanager;

import com.linkintersystems.myai.domain.modelmanager.ModelManagerSwitches;

public interface ModelManagerSwitchRepositoryPort {

    ModelManagerSwitches load();

    void save(ModelManagerSwitches switches);
}
