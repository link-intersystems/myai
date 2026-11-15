package com.linkintersystems.myai.port.in.backup;

public record BackupRestore(int addedServices, int replacedServices, int addedStrategies, int replacedStrategies,
        boolean secretsRestored) {
}
