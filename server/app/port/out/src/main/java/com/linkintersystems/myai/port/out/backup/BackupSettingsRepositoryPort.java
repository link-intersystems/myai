package com.linkintersystems.myai.port.out.backup;

public interface BackupSettingsRepositoryPort {

    boolean enabled();

    void save(boolean enabled);
}
