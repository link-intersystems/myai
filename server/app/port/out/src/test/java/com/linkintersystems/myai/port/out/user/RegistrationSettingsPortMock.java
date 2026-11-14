package com.linkintersystems.myai.port.out.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;

public class RegistrationSettingsPortMock implements RegistrationSettingsPort {

    private RegistrationMode mode = RegistrationMode.DISABLED;

    @Override
    public synchronized RegistrationMode mode() {
        return mode;
    }

    @Override
    public synchronized void save(RegistrationMode changed) {
        mode = changed;
    }
}
