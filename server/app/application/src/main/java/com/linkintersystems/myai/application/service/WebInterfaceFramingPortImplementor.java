package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.out.service.WebInterfaceSettingsPort;
import java.util.Objects;

public final class WebInterfaceFramingPortImplementor implements WebInterfaceFramingPort {

    private final WebInterfaceSettingsPort settings;

    public WebInterfaceFramingPortImplementor(WebInterfaceSettingsPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public boolean framed() {
        return settings.framed();
    }

    @Override
    public void frame(boolean framed) {
        settings.save(framed);
    }
}
