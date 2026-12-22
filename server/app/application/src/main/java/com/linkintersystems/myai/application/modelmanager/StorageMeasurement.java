package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.domain.modelmanager.StorageSpace;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class StorageMeasurement {

    private static final String SCRIPT = "df -P -k \"$1\" | tail -n 1; du -sk \"$1\" 2>/dev/null | tail -n 1";
    private static final long KILOBYTE = 1024;
    private static final String FIELDS = "\\s+";

    private final String storagePath;

    StorageMeasurement(String storagePath) {
        this.storagePath = Objects.requireNonNull(storagePath, "storagePath");
    }

    List<String> command() {
        return List.of("sh", "-c", SCRIPT, "sh", storagePath);
    }

    Optional<StorageSpace> space(List<String> output) {
        if (output.size() < 2) {
            return Optional.empty();
        }
        String[] partition = output.get(output.size() - 2).trim().split(FIELDS);
        String[] storage = output.getLast().trim().split(FIELDS);
        try {
            long total = Long.parseLong(partition[1]) * KILOBYTE;
            long free = Long.parseLong(partition[3]) * KILOBYTE;
            long stored = Long.parseLong(storage[0]) * KILOBYTE;
            return Optional.of(new StorageSpace(stored, Math.min(free, total), total));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
