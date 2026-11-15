package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;

public interface RegistrationSettingsPort {

    RegistrationMode mode();

    void save(RegistrationMode mode);
}
