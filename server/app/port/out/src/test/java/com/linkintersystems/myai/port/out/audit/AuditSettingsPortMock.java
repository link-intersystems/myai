package com.linkintersystems.myai.port.out.audit;

public class AuditSettingsPortMock implements AuditSettingsPort {

    private volatile boolean enabled;

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public void save(boolean enabled) {
        this.enabled = enabled;
    }
}
