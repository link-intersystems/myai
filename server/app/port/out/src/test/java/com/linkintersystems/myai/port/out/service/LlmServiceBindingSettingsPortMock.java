package com.linkintersystems.myai.port.out.service;

public class LlmServiceBindingSettingsPortMock implements LlmServiceBindingSettingsPort {

    private boolean bound = true;

    @Override
    public synchronized boolean bound() {
        return bound;
    }

    @Override
    public synchronized void save(boolean changed) {
        bound = changed;
    }
}
