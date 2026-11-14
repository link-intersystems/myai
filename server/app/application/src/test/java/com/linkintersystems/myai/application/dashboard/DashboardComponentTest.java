package com.linkintersystems.myai.application.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.dashboard.DashboardView;
import com.linkintersystems.myai.port.in.dashboard.DeviceCard;
import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceStatus;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DashboardComponentTest {

    private final LlmDevice gpu = new LlmDevice(new LlmDeviceId("0000:03:00.0"), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of());
    private final LlmDevice cpu = new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "Ryzen", List.of());
    private final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    private final DeviceMetricsPortMock metrics = new DeviceMetricsPortMock();
    private final DeviceHistories histories = new DeviceHistories(Duration.ofMinutes(5));
    private final LlmServiceSummary running = summary("ollama", "Ollama", false, Set.of(gpu.id()));
    private final LlmServiceSummary orphan = summary("orphan", "Gone", true, Set.of());
    private final ServicePanelPort panels = new ServicePanelPort() {
        @Override
        public Optional<String> panel(LlmServiceId id) {
            return Optional.of("<p>panel of " + id + "</p>");
        }

        @Override
        public PanelActionOutcome act(LlmServiceId id, String action, Map<String, List<String>> form) {
            throw new UnsupportedOperationException();
        }
    };
    private final ViewDashboardPortImplementor dashboard = new ViewDashboardPortImplementor(() -> List.of(running, orphan), panels,
            new ListLlmDevicesPortImplementor(discovery), metrics, histories);

    @Test
    void showsEveryServiceWithItsPluginsPanelExceptForUnknownTypes() {
        DashboardView view = dashboard.dashboard();

        assertThat(view.services()).extracting(card -> card.service().name().value(), ServiceCard::panel)
                .containsExactly(tuple("Ollama", Optional.of("<p>panel of ollama</p>")),
                        tuple("Gone", Optional.empty()));
    }

    @Test
    void showsTheAssignedDevicesOfEveryServiceWithTheirMetrics() {
        discovery.put(cpu);
        discovery.put(gpu);
        metrics.put(new DeviceMetrics(gpu.id(), Optional.of(97), Optional.of(30L), Optional.of(32L), Optional.of(71.0), Optional.of(280.0)));

        List<ServiceCard> services = dashboard.dashboard().services();

        assertThat(services.getFirst().devices()).singleElement()
                .satisfies(card -> assertThat(card.metrics()).hasValueSatisfying(measured -> assertThat(measured.loadPercent()).contains(97)));
        assertThat(services.getLast().devices()).isEmpty();
    }

    @Test
    void showsEveryDeviceWithItsCurrentMetricsAndItsSampledHistory() {
        discovery.put(cpu);
        discovery.put(gpu);
        metrics.put(new DeviceMetrics(gpu.id(), Optional.of(97), Optional.of(30L), Optional.of(32L), Optional.of(71.0), Optional.of(280.0)));
        Instant start = Instant.parse("2026-11-13T12:00:00Z");
        for (int sample = 0; sample < 3; sample++) {
            new SampleDeviceMetricsPortImplementor(metrics, histories, Clock.fixed(start.plusSeconds(5L * sample), ZoneOffset.UTC)).sample();
        }

        List<DeviceCard> devices = dashboard.dashboard().devices();

        assertThat(devices).extracting(card -> card.device().id()).containsExactly(gpu.id(), LlmDeviceId.CPU);
        assertThat(devices.getFirst().metrics()).hasValueSatisfying(measured -> assertThat(measured.loadPercent()).contains(97));
        assertThat(devices.getFirst().history()).hasSize(3);
        assertThat(devices.getLast().metrics()).isEmpty();
    }

    private LlmServiceSummary summary(String id, String name, boolean unknownType, Set<LlmDeviceId> devices) {
        return new LlmServiceSummary(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("t"),
                unknownType ? Optional.empty() : Optional.of("Type"), new DeviceAssignment(devices), false, new LlmServiceStatus(LlmServiceState.RUNNING, false), false);
    }
}
