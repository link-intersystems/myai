package com.linkintersystems.myai.port.out.backup;

public class BackupSettingsRepositoryPortMock implements BackupSettingsRepositoryPort {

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
