package com.linkintersystems.myai.port.in.backup;

public interface BackupPort {

    boolean enabled();

    void enable(boolean enabled);

    String export(boolean includeSecrets);

    BackupRestore restore(String content);
}
