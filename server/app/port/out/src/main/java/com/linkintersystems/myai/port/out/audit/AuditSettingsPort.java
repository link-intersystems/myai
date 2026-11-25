package com.linkintersystems.myai.port.out.audit;

public interface AuditSettingsPort {

    boolean enabled();

    void save(boolean enabled);
}
