package com.linkintersystems.myai.port.out.user;

public class RouterAccessSettingsPortMock implements RouterAccessSettingsPort {

    private boolean anonymousAllowed;

    @Override
    public synchronized boolean anonymousAllowed() {
        return anonymousAllowed;
    }

    @Override
    public synchronized void save(boolean allowed) {
        anonymousAllowed = allowed;
    }
}
