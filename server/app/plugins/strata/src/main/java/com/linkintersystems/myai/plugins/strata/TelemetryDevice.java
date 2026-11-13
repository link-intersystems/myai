package com.linkintersystems.myai.plugins.strata;

public record TelemetryDevice(String name, long memoryUsed, long memoryTotal, int utilization, double temperature,
        double power) {
}
