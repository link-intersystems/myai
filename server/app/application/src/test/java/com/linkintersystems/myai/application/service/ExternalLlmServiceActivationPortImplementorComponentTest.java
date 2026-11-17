package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.LlmServiceNotExternalException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import org.junit.jupiter.api.Test;

class ExternalLlmServiceActivationPortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final ExternalLlmServiceActivationPortImplementor activation = fixture.activation();
    private final LlmServiceId remote = fixture.createExternalService("Remote");

    @Test
    void aNewExternalServiceIsActiveAndReachable() {
        assertThat(state(remote)).isEqualTo(LlmServiceState.NOT_MANAGED);
        assertThat(fixture.endpoints().endpointOf(remote.value())).isInstanceOf(ServiceEndpoint.Reachable.class);
    }

    @Test
    void aDeactivatedExternalServiceIsUnreachableUntilActivatedAgain() {
        activation.deactivate(remote);

        assertThat(state(remote)).isEqualTo(LlmServiceState.DEACTIVATED);
        assertThat(fixture.edit().editor(remote).status().isDeactivated()).isTrue();
        assertThat(fixture.endpoints().endpointOf(remote.value()))
                .isEqualTo(new ServiceEndpoint.Unreachable("Remote is deactivated"));

        activation.activate(remote);

        assertThat(state(remote)).isEqualTo(LlmServiceState.NOT_MANAGED);
        assertThat(fixture.endpoints().endpointOf(remote.value())).isInstanceOf(ServiceEndpoint.Reachable.class);
    }

    @Test
    void deactivatingOneExternalServiceKeepsTheOthersActive() {
        LlmServiceId other = fixture.createExternalService("Other");

        activation.deactivate(remote);

        assertThat(state(other)).isEqualTo(LlmServiceState.NOT_MANAGED);
    }

    @Test
    void rejectsManagedUnknownTypeAndMissingServices() {
        LlmServiceId managed = fixture.createService("Ollama");

        assertThatThrownBy(() -> activation.deactivate(managed)).isInstanceOf(LlmServiceNotExternalException.class)
                .hasMessageContaining("Ollama");
        assertThatThrownBy(() -> activation.activate(new LlmServiceId("gone"))).isInstanceOf(LlmServiceNotFoundException.class);
        fixture.removeFakePlugin();
        assertThatThrownBy(() -> activation.deactivate(remote)).isInstanceOf(LlmServiceNotExternalException.class);
        assertThat(fixture.activations.load().services()).isEmpty();
    }

    private LlmServiceState state(LlmServiceId id) {
        return fixture.list().services().stream().filter(summary -> summary.id().equals(id)).findFirst()
                .map(LlmServiceSummary::status).orElseThrow().state();
    }
}
