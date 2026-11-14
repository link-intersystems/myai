package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import com.linkintersystems.myai.port.out.user.RouterAccessSettingsPort;
import java.util.Objects;

public final class RouterAccessPortImplementor implements RouterAccessPort {

    private final RouterAccessSettingsPort settings;

    public RouterAccessPortImplementor(RouterAccessSettingsPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public boolean anonymousAllowed() {
        return settings.anonymousAllowed();
    }

    @Override
    public void allowAnonymous(boolean allowed) {
        settings.save(allowed);
    }
}
