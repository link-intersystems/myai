package com.linkintersystems.myai.adapter.scheduler;

import com.linkintersystems.myai.port.in.dashboard.SampleDeviceMetricsPort;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class DeviceSampler {

    private static final Logger LOG = System.getLogger(DeviceSampler.class.getName());

    private final SampleDeviceMetricsPort sampling;
    private final Duration interval;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofVirtual().name("device-sampler").factory());

    public DeviceSampler(SampleDeviceMetricsPort sampling, Duration interval) {
        this.sampling = Objects.requireNonNull(sampling, "sampling");
        this.interval = Objects.requireNonNull(interval, "interval");
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::sample, 0, interval.toMillis(), TimeUnit.MILLISECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
    }

    private void sample() {
        try {
            sampling.sample();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Sampling the LLM devices failed", e);
        }
    }
}
