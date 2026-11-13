package com.linkintersystems.myai.domain.device;

import java.util.Objects;
import java.util.regex.Pattern;

public record LlmDeviceId(String value) implements Comparable<LlmDeviceId> {

    public static final LlmDeviceId CPU = new LlmDeviceId("cpu");

    private static final Pattern PCI_SLOT = Pattern.compile("[0-9a-f]{4}:[0-9a-f]{2}:[0-9a-f]{2}\\.[0-7]");

    public LlmDeviceId {
        Objects.requireNonNull(value, "value");
        if (!value.equals("cpu") && !PCI_SLOT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid LLM device id, expected cpu or a PCI slot: " + value);
        }
    }

    public boolean isCpu() {
        return equals(CPU);
    }

    @Override
    public int compareTo(LlmDeviceId other) {
        if (isCpu() != other.isCpu()) {
            return isCpu() ? 1 : -1;
        }
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
