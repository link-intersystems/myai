package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;

public interface ContainerFilesSettingsPort {

    ContainerFilesSettings settings();

    void change(ContainerFilesSettings settings);
}
