package com.linkintersystems.myai.application.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ActiveLlmProfileGuardComponentTest {

    private final LlmProfileSwitchFixture fixture = new LlmProfileSwitchFixture();
    private final LlmServiceId ollama = fixture.managed("ollama", "Ollama");
    private final LlmServiceId big = fixture.managed("big", "Big model");
    private final LlmServiceId remote = fixture.external("remote", "Remote");
    private final RoutingStrategyId payload = fixture.strategy("payload", "Payload");
    private final RoutingStrategyId direct = fixture.strategy("direct", "Direct");
    private final LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), ollama, remote);

    @Test
    void aManualStartEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualLifecycle.start(big, ConflictResolution.ASK);

        assertThat(fixture.isRunning(big)).isTrue();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualStopEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualLifecycle.stop(ollama);

        assertThat(fixture.isRunning(ollama)).isFalse();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualRestartEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualLifecycle.restart(ollama);

        assertThat(fixture.isRunning(ollama)).isTrue();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualDeactivationOfAnExternalServiceEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualExternalActivation.deactivate(remote);

        assertThat(fixture.isActive(remote)).isFalse();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualActivationOfAnExternalServiceEndsTheActiveProfile() {
        fixture.externalActivation.deactivate(remote);
        fixture.profile("off", "Everything off", Optional.empty());
        fixture.switcher.switchTo(Optional.of(new LlmProfileId("off")));

        fixture.manualExternalActivation.activate(remote);

        assertThat(fixture.isActive(remote)).isTrue();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualRoutingStrategyActivationEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualRouting.activate(direct);

        assertThat(fixture.activeStrategy()).contains(direct);
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aManualRouterDeactivationEndsTheActiveProfile() {
        switchToCoding();

        fixture.manualRouting.deactivate();

        assertThat(fixture.activeStrategy()).isEmpty();
        assertThat(fixture.activeProfile()).isEmpty();
    }

    @Test
    void aStartThatOnlyAsksAboutADeviceConflictKeepsTheActiveProfile() {
        LlmDeviceId gpu = new LlmDeviceId("0000:03:00.0");
        fixture.discovery.put(new LlmDevice(gpu, LlmDeviceKind.DISCRETE_GPU, "R9700", List.of("/dev/dri/renderD128")));
        LlmServiceId first = onDevice("first", "First", gpu);
        LlmServiceId second = onDevice("second", "Second", gpu);
        fixture.profile("gpu", "GPU", Optional.empty(), first);
        fixture.switcher.switchTo(Optional.of(new LlmProfileId("gpu")));

        StartOutcome outcome = fixture.manualLifecycle.start(second, ConflictResolution.ASK);

        assertThat(outcome).isInstanceOf(StartOutcome.DeviceConflict.class);
        assertThat(fixture.activeProfile()).contains(new LlmProfileId("gpu"));
    }

    @Test
    void aFailedManualChangeKeepsTheActiveProfile() {
        switchToCoding();

        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> fixture.manualLifecycle.stop(new LlmServiceId("missing")));

        assertThat(fixture.activeProfile()).contains(coding);
        assertThat(fixture.switcher.switchTo(Optional.empty())).isEmpty();
    }

    @Test
    void everyManualChangeIsRejectedWhileASwitchRuns() {
        fixture.background.hold();
        fixture.switcher.switchTo(Optional.of(coding));

        List<ThrowingCallable> manualChanges = List.of(
                () -> fixture.manualLifecycle.start(big, ConflictResolution.START_ANYWAY),
                () -> fixture.manualLifecycle.stop(ollama),
                () -> fixture.manualLifecycle.restart(ollama),
                () -> fixture.manualExternalActivation.activate(remote),
                () -> fixture.manualExternalActivation.deactivate(remote),
                () -> fixture.manualRouting.activate(direct),
                () -> fixture.manualRouting.deactivate());

        manualChanges.forEach(change -> assertThatExceptionOfType(SwitchInProgressException.class).isThrownBy(change)
                .withMessage("A switch to the LLM profile Coding is in progress"));
        assertThat(fixture.isRunning(big)).isFalse();
        assertThat(fixture.activeProfile()).contains(coding);
        fixture.background.release();
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void aSwitchIsRejectedWhileAManualChangeRuns() {
        fixture.guard.manualChange(() -> assertThatExceptionOfType(SwitchInProgressException.class)
                .isThrownBy(() -> fixture.switcher.switchTo(Optional.of(coding))).withMessage("A manual change is in progress"));

        assertThat(fixture.activeProfile()).isEmpty();
        switchToCoding();
    }

    @Test
    void aManualChangeKeepsAProfileThatBecameActiveMeanwhile() {
        switchToCoding();
        LlmProfileId agents = fixture.profile("agents", "Agents", Optional.empty());

        fixture.guard.manualChange(() -> fixture.profiles.save(fixture.profiles.load().activated(agents)));

        assertThat(fixture.activeProfile()).contains(agents);
    }

    @Test
    void aServiceThatStopsByItselfKeepsTheActiveProfile() {
        switchToCoding();

        fixture.runtime.stop(fixture.runtime.containerOf(ollama).orElseThrow());

        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void theAppsSuspendAndResumeKeepTheActiveProfile() {
        switchToCoding();

        fixture.suspension().suspend();
        fixture.suspension().resume();

        assertThat(fixture.isRunning(ollama)).isTrue();
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void aPluginPanelActionKeepsTheActiveProfile() {
        switchToCoding();
        fixture.http.respond("POST", "http://c1:8000/pull", 200, "{}");

        fixture.panel().act(ollama, "pull", Map.of("model", List.of("qwen3")));

        assertThat(fixture.http.requests()).isNotEmpty();
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void editingAMembersSettingsKeepsTheActiveProfile() {
        switchToCoding();

        fixture.edit().submit(ollama, new LlmServiceChanges(new LlmServiceName("Ollama"), Set.of(),
                Map.of("context", List.of("8192"))));

        assertThat(fixture.services.find(ollama).orElseThrow().settings()).containsEntry("context", "8192");
        assertThat(fixture.activeProfile()).contains(coding);
    }

    private void switchToCoding() {
        fixture.switcher.switchTo(Optional.of(coding));
        assertThat(fixture.activeProfile()).contains(coding);
    }

    private LlmServiceId onDevice(String id, String name, LlmDeviceId device) {
        LlmService service = new LlmService(new LlmServiceId(id), new LlmServiceName(name), LlmProfileSwitchFixture.FAKE,
                Map.of("context", "4096"), new DeviceAssignment(Set.of(device)));
        fixture.services.save(service);
        return service.id();
    }
}
