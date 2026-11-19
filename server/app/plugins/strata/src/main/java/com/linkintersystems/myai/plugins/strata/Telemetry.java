package com.linkintersystems.myai.plugins.strata;

import java.util.List;
import java.util.Locale;

public record Telemetry(String state, String model, long context, int active, int slots, int queued, double lastTokensPerSecond,
        long ramUsed, long ramTotal, long requests, long outputTokens, List<TelemetryDevice> devices,
        List<ActiveRequest> activeRequests) {

    public Telemetry {
        devices = List.copyOf(devices);
        activeRequests = List.copyOf(activeRequests);
    }

    public String lastSpeed() {
        return lastTokensPerSecond > 0 ? String.format(Locale.ROOT, "%.1f tok/s", lastTokensPerSecond) : "—";
    }
}
