package com.linkintersystems.myai.port.out.throughput;

public class ThroughputSettingsRepositoryPortMock implements ThroughputSettingsRepositoryPort {

    private boolean enabled = true;

    @Override
    public synchronized boolean enabled() {
        return enabled;
    }

    @Override
    public synchronized void save(boolean changed) {
        enabled = changed;
    }
}
