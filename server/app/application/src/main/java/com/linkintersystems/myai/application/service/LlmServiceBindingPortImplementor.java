package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.LlmServiceBindingPort;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPort;
import java.util.Objects;

public final class LlmServiceBindingPortImplementor implements LlmServiceBindingPort {

    private final LlmServiceBindingSettingsPort settings;

    public LlmServiceBindingPortImplementor(LlmServiceBindingSettingsPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public boolean bound() {
        return settings.bound();
    }

    @Override
    public void bind(boolean bound) {
        settings.save(bound);
    }
}
