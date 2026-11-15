package com.linkintersystems.myai.domain.containerfile;

import java.time.Duration;
import java.util.Objects;

public record ContainerFilesSettings(boolean enabled, ReadBudget budget, int previewBytes, int maxEntries) {

    private static final int KILOBYTE = 1024;
    private static final int MIN_PREVIEW_BYTES = 16 * KILOBYTE;
    private static final int MAX_PREVIEW_BYTES = 4096 * KILOBYTE;
    private static final int MIN_ENTRIES = 100;
    private static final int MAX_ENTRIES = 100_000;

    public static final ContainerFilesSettings DEFAULTS = new ContainerFilesSettings(true,
            new ReadBudget(Duration.ofSeconds(5), 1024L * KILOBYTE * KILOBYTE), 256 * KILOBYTE, 1000);

    public ContainerFilesSettings {
        Objects.requireNonNull(budget, "budget");
        if (previewBytes < MIN_PREVIEW_BYTES || previewBytes > MAX_PREVIEW_BYTES) {
            throw new IllegalArgumentException("A text file preview shows 16 to 4096 KB");
        }
        if (maxEntries < MIN_ENTRIES || maxEntries > MAX_ENTRIES) {
            throw new IllegalArgumentException("A directory shows 100 to 100000 entries");
        }
    }

    public int previewKilobytes() {
        return previewBytes / KILOBYTE;
    }
}
