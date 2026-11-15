package com.linkintersystems.myai.adapter.sysfs;

import java.util.Objects;
import java.util.Optional;

final class ProcMemory {

    private static final long KIBIBYTE = 1024;

    private final String meminfo;

    ProcMemory(String meminfo) {
        this.meminfo = Objects.requireNonNull(meminfo, "meminfo");
    }

    Optional<Long> total() {
        return kilobytes("MemTotal").map(value -> value * KIBIBYTE);
    }

    Optional<Long> used() {
        return total().flatMap(total -> kilobytes("MemAvailable").map(available -> total - available * KIBIBYTE));
    }

    private Optional<Long> kilobytes(String field) {
        return meminfo.lines().filter(line -> line.startsWith(field + ":")).findFirst()
                .map(line -> line.substring(field.length() + 1).replace("kB", "").strip())
                .map(Long::parseLong);
    }
}
