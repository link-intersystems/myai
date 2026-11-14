package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RememberMeSettings;

public interface RememberMeSettingsPort {

    RememberMeSettings settings();

    void save(RememberMeSettings settings);
}
