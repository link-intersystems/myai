package com.linkintersystems.myai.domain.device;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DeviceHistoriesTest {

    private final LlmDeviceId gpu = new LlmDeviceId("0000:03:00.0");
    private final DeviceHistories histories = new DeviceHistories(Duration.ofMinutes(5));
    private final Instant start = Instant.parse("2026-11-13T12:00:00Z");

    @Test
    void keepsTheSamplesOfTheLastFiveMinutesInOrder() {
        for (int second = 0; second <= 400; second += 5) {
            histories.record(start.plusSeconds(second), List.of(metrics(second % 100)));
        }

        List<MetricSample> history = histories.of(gpu);
        assertThat(history).hasSize(61);
        assertThat(history.getFirst().at()).isEqualTo(start.plusSeconds(100));
        assertThat(history.getLast().loadPercent()).contains(0);
    }

    @Test
    void forgetsDevicesThatAreNoLongerMeasured() {
        histories.record(start, List.of(metrics(50)));
        histories.record(start.plusSeconds(301), List.of());

        assertThat(histories.of(gpu)).isEmpty();
    }

    @Test
    void recordsTheMemoryShareOfEachSample() {
        histories.record(start, List.of(new DeviceMetrics(gpu, Optional.empty(), Optional.of(8L), Optional.of(32L), Optional.empty(),
                Optional.empty())));

        assertThat(histories.of(gpu).getFirst().memoryPercent()).contains(25);
    }

    @Test
    void recordsTheClockOfEachSample() {
        histories.record(start, List.of(new DeviceMetrics(gpu, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.of(2350), Optional.of(2500), Optional.empty())));

        assertThat(histories.of(gpu).getFirst().clockMegahertz()).contains(2350);
    }

    @Test
    void computesTheMemoryShare() {
        DeviceMetrics metrics = new DeviceMetrics(gpu, Optional.empty(), Optional.of(8L), Optional.of(32L), Optional.empty(),
                Optional.empty());

        assertThat(metrics.memoryPercent()).contains(25);
    }

    private DeviceMetrics metrics(int load) {
        return new DeviceMetrics(gpu, Optional.of(load), Optional.empty(), Optional.empty(), Optional.of(60.0), Optional.empty());
    }
}
