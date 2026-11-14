package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceRunReport;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import org.junit.jupiter.api.Test;

class LlmServiceSuspensionPortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final LlmServiceSuspensionPortImplementor suspension = fixture.suspension();
    private final LlmServiceId ollama = fixture.createService("Ollama");
    private final LlmServiceId strata = fixture.createService("Strata");

    @Test
    void suspendStopsAllRunningServicesAndResumeStartsThemAgain() {
        fixture.lifecycle().start(ollama, ConflictResolution.START_ANYWAY);
        fixture.lifecycle().start(strata, ConflictResolution.START_ANYWAY);

        assertThat(suspension.suspend().succeeded()).containsExactlyInAnyOrder(ollama, strata);
        assertThat(isRunning(ollama)).isFalse();
        assertThat(isRunning(strata)).isFalse();

        assertThat(suspension.resume().succeeded()).containsExactlyInAnyOrder(ollama, strata);
        assertThat(isRunning(ollama)).isTrue();
        assertThat(isRunning(strata)).isTrue();
    }

    @Test
    void resumesOnlyTheServicesThatRanBefore() {
        fixture.lifecycle().start(ollama, ConflictResolution.START_ANYWAY);
        fixture.lifecycle().start(strata, ConflictResolution.START_ANYWAY);
        fixture.lifecycle().stop(strata);
        stopContainerOf(ollama);

        suspension.resume();

        assertThat(isRunning(ollama)).isTrue();
        assertThat(fixture.runtime.containerOf(strata)).hasValueSatisfying(container -> assertThat(container.isRunning()).isFalse());
    }

    @Test
    void leavesServicesThatAlreadyRunAlone() {
        fixture.lifecycle().start(ollama, ConflictResolution.START_ANYWAY);

        assertThat(suspension.resume().succeeded()).isEmpty();
        assertThat(fixture.runtime.createdContainers()).isEqualTo(1);
    }

    @Test
    void reportsServicesThatCannotStartAndStillRemembersThem() {
        fixture.lifecycle().start(ollama, ConflictResolution.START_ANYWAY);
        stopContainerOf(ollama);
        fixture.removeFakePlugin();

        LlmServiceRunReport report = suspension.resume();

        assertThat(report.failed()).singleElement().satisfies(failure -> assertThat(failure.service()).isEqualTo(ollama));
        assertThat(fixture.runState.running()).containsExactly(ollama);
    }

    @Test
    void forgetsRemovedServices() {
        fixture.runState.markRunning(new LlmServiceId("gone"));

        assertThat(suspension.resume().failed()).isEmpty();
        assertThat(fixture.runState.running()).isEmpty();
    }

    @Test
    void doesNothingWhenTheServicesAreNotBoundToMyai() {
        fixture.lifecycle().start(ollama, ConflictResolution.START_ANYWAY);
        fixture.bindingSettings.save(false);

        assertThat(suspension.suspend().succeeded()).isEmpty();
        assertThat(isRunning(ollama)).isTrue();

        stopContainerOf(ollama);
        assertThat(suspension.resume().succeeded()).isEmpty();
        assertThat(isRunning(ollama)).isFalse();
    }

    private void stopContainerOf(LlmServiceId service) {
        fixture.runtime.stop(fixture.runtime.containerOf(service).orElseThrow());
    }

    private boolean isRunning(LlmServiceId service) {
        return fixture.runtime.containerOf(service).filter(ManagedContainer::isRunning).isPresent();
    }
}
