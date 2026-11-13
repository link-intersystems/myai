package com.linkintersystems.myai.application.dashboard;

import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.port.in.dashboard.SampleDeviceMetricsPort;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPort;
import java.time.Clock;
import java.util.Objects;

public final class SampleDeviceMetricsPortImplementor implements SampleDeviceMetricsPort {

    private final DeviceMetricsPort metrics;
    private final DeviceHistories histories;
    private final Clock clock;

    public SampleDeviceMetricsPortImplementor(DeviceMetricsPort metrics, DeviceHistories histories, Clock clock) {
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.histories = Objects.requireNonNull(histories, "histories");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void sample() {
        histories.record(clock.instant(), metrics.read());
    }
}
