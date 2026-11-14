package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;

public class ContainerFilesSettingsRepositoryPortMock implements ContainerFilesSettingsRepositoryPort {

    private ContainerFilesSettings settings = ContainerFilesSettings.DEFAULTS;

    @Override
    public synchronized ContainerFilesSettings load() {
        return settings;
    }

    @Override
    public synchronized void save(ContainerFilesSettings changed) {
        settings = changed;
    }
}
