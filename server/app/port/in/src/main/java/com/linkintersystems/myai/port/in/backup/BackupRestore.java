package com.linkintersystems.myai.port.in.backup;

import java.util.List;
import java.util.Objects;

public record BackupRestore(Restored services, Restored strategies, Restored users, List<String> usersWithoutPassword,
        boolean actingUserKept, boolean secretsRestored) {

    public BackupRestore {
        Objects.requireNonNull(services, "services");
        Objects.requireNonNull(strategies, "strategies");
        Objects.requireNonNull(users, "users");
        usersWithoutPassword = List.copyOf(Objects.requireNonNull(usersWithoutPassword, "usersWithoutPassword"));
    }

    public record Restored(int added, int replaced) {
    }
}
