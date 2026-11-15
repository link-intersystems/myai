package com.linkintersystems.myai.domain.backup;

public final class UnreadableBackupException extends RuntimeException {

    public UnreadableBackupException(String message) {
        super(message);
    }

    public UnreadableBackupException(String message, Throwable cause) {
        super(message, cause);
    }
}
