package com.linkintersystems.myai.port.out.service;

public class WebInterfaceSettingsPortMock implements WebInterfaceSettingsPort {

    private boolean framed = true;

    @Override
    public synchronized boolean framed() {
        return framed;
    }

    @Override
    public synchronized void save(boolean changed) {
        framed = changed;
    }
}
