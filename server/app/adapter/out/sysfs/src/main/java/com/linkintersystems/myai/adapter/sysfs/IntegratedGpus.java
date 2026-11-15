package com.linkintersystems.myai.adapter.sysfs;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public record IntegratedGpus(Set<String> pciIds) {

    private static final Pattern PCI_ID = Pattern.compile("0x[0-9a-f]{4}:0x[0-9a-f]{4}");

    public IntegratedGpus {
        Objects.requireNonNull(pciIds, "pciIds");
        pciIds = Set.copyOf(pciIds.stream().map(id -> id.strip().toLowerCase(Locale.ROOT)).toList());
        pciIds.stream().filter(id -> !PCI_ID.matcher(id).matches()).findFirst().ifPresent(id -> {
            throw new IllegalArgumentException("Invalid PCI id, expected 0xvvvv:0xdddd: " + id);
        });
    }

    boolean contains(String vendor, String device) {
        return pciIds.contains((vendor + ":" + device).toLowerCase(Locale.ROOT));
    }
}
