package com.linkintersystems.myai.adapter.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class DeviceSamplerTest {

    @Test
    void samplesRepeatedlyAndKeepsGoingAfterAFailure() {
        AtomicInteger samples = new AtomicInteger();
        DeviceSampler sampler = new DeviceSampler(() -> {
            if (samples.incrementAndGet() == 1) {
                throw new IllegalStateException("sysfs hiccup");
            }
        }, Duration.ofMillis(10));

        sampler.start();
        await().atMost(Duration.ofSeconds(5)).until(() -> samples.get() >= 3);
        sampler.stop();

        assertThat(samples.get()).isGreaterThanOrEqualTo(3);
    }
}
