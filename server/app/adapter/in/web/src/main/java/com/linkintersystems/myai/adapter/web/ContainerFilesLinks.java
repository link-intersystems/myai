package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import java.util.Objects;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public final class ContainerFilesLinks {

    private final ContainerFilesSettingsPort settings;

    public ContainerFilesLinks(ContainerFilesSettingsPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @ModelAttribute("containerFilesEnabled")
    public boolean enabled() {
        return settings.settings().enabled();
    }
}
