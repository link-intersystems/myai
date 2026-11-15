package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.domain.routing.RouterSettings;

public class RouterSettingsRepositoryPortMock implements RouterSettingsRepositoryPort {

    private RouterSettings settings = RouterSettings.NONE;

    @Override
    public RouterSettings load() {
        return settings;
    }

    @Override
    public void save(RouterSettings settings) {
        this.settings = settings;
    }
}
