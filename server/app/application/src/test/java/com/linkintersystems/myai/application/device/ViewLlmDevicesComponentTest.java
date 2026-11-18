package com.linkintersystems.myai.application.device;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.application.dashboard.SampleDeviceMetricsPortImplementor;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.device.DeviceCard;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceStatus;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ViewLlmDevicesComponentTest {

    private final LlmDevice gpu = new LlmDevice(new LlmDeviceId("0000:03:00.0"), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of());
    private final LlmDevice cpu = new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "Ryzen", List.of());
    private final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    private final DeviceMetricsPortMock metrics = new DeviceMetricsPortMock();
    private final DeviceHistories histories = new DeviceHistories(Duration.ofMinutes(5));
    private final LlmServiceSummary onGpu = summary("ollama", Set.of(gpu.id()), LlmServiceState.RUNNING);
    private final LlmServiceSummary onBoth = summary("strata", Set.of(gpu.id(), LlmDeviceId.CPU), LlmServiceState.RUNNING);
    private final LlmServiceSummary stoppedFirstByName = summary("aaa", Set.of(gpu.id()), LlmServiceState.STOPPED);
    private final LlmServiceSummary starting = summary("zeta", Set.of(gpu.id()), LlmServiceState.STARTING);
    private final ViewLlmDevicesPortImplementor devices = new ViewLlmDevicesPortImplementor(new ListLlmDevicesPortImplementor(discovery),
            metrics, histories, () -> List.of(onGpu, onBoth));

    @Test
    void showsEveryDeviceWithItsCurrentMetricsAndItsSampledHistory() {
        discovery.put(cpu);
        discovery.put(gpu);
        metrics.put(new DeviceMetrics(gpu.id(), Optional.of(97), Optional.of(30L), Optional.of(32L), Optional.of(71.0), Optional.of(280.0)));
        Instant start = Instant.parse("2026-11-13T12:00:00Z");
        for (int sample = 0; sample < 3; sample++) {
            new SampleDeviceMetricsPortImplementor(metrics, histories, Clock.fixed(start.plusSeconds(5L * sample), ZoneOffset.UTC)).sample();
        }

        List<DeviceCard> cards = devices.deviceCards();

        assertThat(cards).extracting(card -> card.device().id()).containsExactly(gpu.id(), LlmDeviceId.CPU);
        assertThat(cards.getFirst().metrics()).hasValueSatisfying(measured -> assertThat(measured.loadPercent()).contains(97));
        assertThat(cards.getFirst().history()).hasSize(3);
        assertThat(cards.getLast().metrics()).isEmpty();
    }

    @Test
    void showsTheServicesAssignedToEachDevice() {
        discovery.put(cpu);
        discovery.put(gpu);

        List<DeviceCard> cards = devices.deviceCards();

        assertThat(cards.getFirst().assignedServices()).containsExactly(onGpu, onBoth);
        assertThat(cards).extracting(card -> card.device().label()).containsExactly("GPU 0", "CPU");
        assertThat(cards.getLast().assignedServices()).containsExactly(onBoth);
    }

    @Test
    void listsTheOnlineServicesOfEachDeviceBeforeTheOfflineOnes() {
        discovery.put(gpu);
        ViewLlmDevicesPortImplementor mixed = new ViewLlmDevicesPortImplementor(new ListLlmDevicesPortImplementor(discovery),
                metrics, histories, () -> List.of(stoppedFirstByName, starting, onGpu, onBoth));

        assertThat(mixed.deviceCards().getFirst().assignedServices()).containsExactly(onGpu, onBoth, starting, stoppedFirstByName);
    }

    private LlmServiceSummary summary(String id, Set<LlmDeviceId> assigned, LlmServiceState state) {
        return new LlmServiceSummary(new LlmServiceId(id), new LlmServiceName(id), new LlmServiceTypeId("t"), Optional.of("Type"),
                new DeviceAssignment(assigned), false, new LlmServiceStatus(state, false), List.of(), id);
    }
}
