package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import java.time.Duration;
import java.util.Objects;

record ContainerFilesForm(boolean enabled, String budgetSeconds, String budgetMegabytes, String previewKilobytes,
        String maxEntries) {

    private static final long BYTES_PER_MEGABYTE = 1024 * 1024;
    private static final int BYTES_PER_KILOBYTE = 1024;

    ContainerFilesForm {
        Objects.requireNonNull(budgetSeconds, "budgetSeconds");
        Objects.requireNonNull(budgetMegabytes, "budgetMegabytes");
        Objects.requireNonNull(previewKilobytes, "previewKilobytes");
        Objects.requireNonNull(maxEntries, "maxEntries");
    }

    ContainerFilesSettings settings() {
        try {
            ReadBudget budget = new ReadBudget(Duration.ofSeconds(Long.parseLong(budgetSeconds.strip())),
                    Math.multiplyExact(Long.parseLong(budgetMegabytes.strip()), BYTES_PER_MEGABYTE));
            return new ContainerFilesSettings(enabled, budget,
                    Math.multiplyExact(Integer.parseInt(previewKilobytes.strip()), BYTES_PER_KILOBYTE), Integer.parseInt(maxEntries.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Container files settings must be whole numbers", e);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
}
