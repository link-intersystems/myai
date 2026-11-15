package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;

public interface ContainerFilesSettingsRepositoryPort {

    ContainerFilesSettings load();

    void save(ContainerFilesSettings settings);
}
