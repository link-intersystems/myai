package com.linkintersystems.myai.port.in.backup;

import com.linkintersystems.myai.port.in.user.AuthenticatedUser;

public interface BackupPort {

    boolean enabled();

    void enable(boolean enabled);

    String export(boolean includeSecrets);

    BackupRestore restore(String content, AuthenticatedUser acting);
}
