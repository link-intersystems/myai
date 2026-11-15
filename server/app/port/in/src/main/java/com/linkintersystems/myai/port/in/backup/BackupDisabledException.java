package com.linkintersystems.myai.port.in.backup;

public final class BackupDisabledException extends RuntimeException {

    public BackupDisabledException() {
        super("Backup is switched off");
    }
}
