package com.linkintersystems.myai.application.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.device.ViewLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.throughput.ViewThroughputPortImplementor;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.DeviceHistories;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.throughput.ModelThroughput;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.domain.throughput.TokenRate;
import com.linkintersystems.myai.port.in.dashboard.DashboardView;
import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceStatus;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPortMock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DashboardComponentTest {

    private final LlmDevice gpu = new LlmDevice(new LlmDeviceId("0000:03:00.0"), LlmDeviceKind.DISCRETE_GPU, "R9700", List.of());
    private final LlmDevice cpu = new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "Ryzen", List.of());
    private final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    private final LlmServiceSummary running = summary("ollama", "Ollama", false, Set.of(gpu.id()));
    private final LlmServiceSummary orphan = summary("orphan", "Gone", true, Set.of());
    private final ServicePanelPort panels = new ServicePanelPort() {
        @Override
        public Optional<String> panel(LlmServiceId id) {
            return Optional.of("<p>panel of " + id + "</p>");
        }

        @Override
        public Optional<String> summary(LlmServiceId id) {
            return Optional.of("<p>summary of " + id + "</p>");
        }

        @Override
        public PanelActionOutcome act(LlmServiceId id, String action, Map<String, List<String>> form) {
            throw new UnsupportedOperationException();
        }
    };
    private final ThroughputHistory throughput = new ThroughputHistory(10);
    private final ViewDashboardPortImplementor dashboard = new ViewDashboardPortImplementor(() -> List.of(running, orphan), panels,
            new ViewLlmDevicesPortImplementor(new ListLlmDevicesPortImplementor(discovery), new DeviceMetricsPortMock(),
                    new DeviceHistories(Duration.ofMinutes(5)), () -> List.of(running, orphan)),
            new ViewThroughputPortImplementor(new ThroughputSettingsRepositoryPortMock(), throughput));

    @Test
    void showsEveryServiceWithItsPluginsSummaryExceptForUnknownTypes() {
        DashboardView view = dashboard.dashboard();

        assertThat(view.services()).extracting(card -> card.service().name().value(), ServiceCard::summary)
                .containsExactly(tuple("Gone", Optional.empty()),
                        tuple("Ollama", Optional.of("<p>summary of ollama</p>")));
    }

    @Test
    void showsTheTokensPerSecondMeasuredForEachService() {
        throughput.record("ollama", "qwen3:8b", new TokenRate(42));

        assertThat(dashboard.dashboard().services()).extracting(card -> card.service().name().value(), ServiceCard::throughput)
                .containsExactly(tuple("Gone", List.of()),
                        tuple("Ollama", List.of(new ModelThroughput("qwen3:8b", new TokenRate(42), new TokenRate(42), 1))));
    }

    @Test
    void listsOnlineServicesFirstThenStartingStoppedAndExternalOnesEachByName() {
        LlmServiceSummary stoppedA = summary("a", "alpha", LlmServiceState.STOPPED);
        LlmServiceSummary onlineZ = summary("z", "Zeta", LlmServiceState.RUNNING);
        LlmServiceSummary onlineB = summary("b", "beta", LlmServiceState.RUNNING);
        LlmServiceSummary external = summary("e", "Echo", LlmServiceState.NOT_MANAGED);
        LlmServiceSummary starting = summary("s", "Sigma", LlmServiceState.STARTING);
        ViewDashboardPortImplementor sorted = new ViewDashboardPortImplementor(() -> List.of(stoppedA, onlineZ, external, starting, onlineB),
                panels, () -> List.of(), service -> List.of());

        assertThat(sorted.dashboard().services()).extracting(card -> card.service().name().value())
                .containsExactly("beta", "Zeta", "Sigma", "alpha", "Echo");
    }

    @Test
    void showsTheLlmDevicesAssignedToEachService() {
        discovery.put(cpu);
        discovery.put(gpu);

        List<ServiceCard> cards = dashboard.dashboard().services();

        assertThat(cards.getLast().devices()).extracting(card -> card.device().id()).containsExactly(gpu.id());
        assertThat(cards.getFirst().devices()).isEmpty();
    }

    private LlmServiceSummary summary(String id, String name, LlmServiceState state) {
        return new LlmServiceSummary(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("t"), Optional.of("Type"),
                new DeviceAssignment(Set.of()), false, new LlmServiceStatus(state, false), List.of(), id);
    }

    private LlmServiceSummary summary(String id, String name, boolean unknownType, Set<LlmDeviceId> devices) {
        return new LlmServiceSummary(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("t"),
                unknownType ? Optional.empty() : Optional.of("Type"), new DeviceAssignment(devices), false, new LlmServiceStatus(LlmServiceState.RUNNING, false), List.of(), id);
    }
}
