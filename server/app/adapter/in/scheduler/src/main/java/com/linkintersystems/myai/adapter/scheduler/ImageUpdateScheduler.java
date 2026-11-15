package com.linkintersystems.myai.adapter.scheduler;

import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class ImageUpdateScheduler {

    private static final Logger LOG = System.getLogger(ImageUpdateScheduler.class.getName());

    private final ImageUpdateCheckPort checks;
    private final Duration tick;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofVirtual().name("image-update-check").factory());

    public ImageUpdateScheduler(ImageUpdateCheckPort checks, Duration tick) {
        this.checks = Objects.requireNonNull(checks, "checks");
        this.tick = Objects.requireNonNull(tick, "tick");
    }

    public void start() {
        scheduler.scheduleWithFixedDelay(this::checkDue, tick.toMillis(), tick.toMillis(), TimeUnit.MILLISECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
    }

    private void checkDue() {
        try {
            checks.checkDue();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Checking the image versions of the LLM services failed", e);
        }
    }
}
