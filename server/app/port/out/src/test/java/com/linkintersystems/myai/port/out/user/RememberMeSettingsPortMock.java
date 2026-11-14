package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RememberMeSettings;
import java.time.Duration;

public class RememberMeSettingsPortMock implements RememberMeSettingsPort {

    private RememberMeSettings settings = new RememberMeSettings(true, Duration.ofDays(30), true);

    @Override
    public synchronized RememberMeSettings settings() {
        return settings;
    }

    @Override
    public synchronized void save(RememberMeSettings changed) {
        settings = changed;
    }
}
