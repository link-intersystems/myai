package com.linkintersystems.myai.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryCredentials;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.ConflictingService;
import com.linkintersystems.myai.port.in.service.LlmServiceCannotStartException;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LlmServiceLifecyclePortImplementorComponentTest {

    private final LlmServiceFixture fixture = new LlmServiceFixture();
    private final LlmServiceLifecyclePortImplementor lifecycle = fixture.lifecycle();
    private final LlmServiceId ollama = fixture.createService("Ollama");

    @Test
    void startsAContainerFromThePluginsSpecWithSecretsAndAssignedDevices() {
        fixture.assign(ollama, fixture.gpu0.id());
        fixture.edit().submit(ollama, changes("Ollama", Set.of(fixture.gpu0.id()), "8192", "s3cret"));

        assertThat(lifecycle.start(ollama, ConflictResolution.ASK)).isInstanceOf(StartOutcome.Started.class);

        ManagedContainer container = fixture.runtime.containerOf(ollama).orElseThrow();
        assertThat(container.isRunning()).isTrue();
        assertThat(fixture.runtime.specOf(container).environment()).containsEntry("CONTEXT", "8192").containsEntry("TOKEN", "s3cret");
        assertThat(fixture.runtime.specOf(container).deviceNodes()).containsExactly("/dev/dri/renderD3");
        assertThat(status(ollama)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void pullsTheImageWithTheCredentialOfItsRegistry() {
        RegistryCredential dockerHub = new RegistryCredential(new RegistryHost("docker.io"), "whale", new Secret("s3cret"),
                Instant.parse("2026-11-15T10:00:00Z"));
        fixture.registryCredentials.save(RegistryCredentials.NONE.with(dockerHub));

        lifecycle.start(ollama, ConflictResolution.ASK);

        assertThat(fixture.runtime.pullCredentialOf(ollama)).contains(dockerHub);
    }

    @Test
    void namesTheRegistryThatRefusedThePull() {
        fixture.runtime.rejectPulls(true);

        assertThatThrownBy(() -> lifecycle.start(ollama, ConflictResolution.ASK)).isInstanceOf(LlmServiceCannotStartException.class)
                .hasMessageContaining("failed: the registry docker.io needs a login");

        fixture.registryCredentials.save(RegistryCredentials.NONE.with(new RegistryCredential(new RegistryHost("docker.io"), "whale",
                new Secret("wrong"), Instant.parse("2026-11-15T10:00:00Z"))));

        assertThatThrownBy(() -> lifecycle.start(ollama, ConflictResolution.ASK)).isInstanceOf(LlmServiceCannotStartException.class)
                .hasMessageContaining("failed: the registry docker.io rejected the registry credential")
                .hasMessageNotContaining("wrong");
    }

    @Test
    void namesTheReasonWhyTheImageCouldNotBeBuilt() {
        fixture.runtime.failBuilds("When using COPY with more than one source file, the destination must be a directory");

        assertThatThrownBy(() -> lifecycle.start(ollama, ConflictResolution.ASK)).isInstanceOf(LlmServiceCannotStartException.class)
                .hasMessage("Building fake/llm:1 failed: When using COPY with more than one source file, the destination must be a directory");
    }

    @Test
    void reportsTheRunningServiceWithTheSameUrlNameAndStartsNothingWhenAsked() {
        LlmServiceId other = runningServiceReachableAs("Ollama old", "ollama");
        fixture.reachableAs(ollama, "ollama");

        StartOutcome outcome = lifecycle.start(ollama, ConflictResolution.ASK);

        assertThat(outcome).isInstanceOfSatisfying(StartOutcome.UrlNameConflict.class, conflict ->
                assertThat(conflict.running()).extracting(ConflictingService::id).containsExactly(other));
        assertThat(fixture.runtime.containerOf(ollama)).isEmpty();
    }

    @Test
    void stopsTheServiceWithTheSameUrlNameWhenTheUserChoosesSoOrStartsAnyway() {
        LlmServiceId other = runningServiceReachableAs("Ollama old", "ollama");
        fixture.reachableAs(ollama, "ollama");

        assertThat(lifecycle.start(ollama, ConflictResolution.STOP_SAME_URL_NAME)).isInstanceOf(StartOutcome.Started.class);
        assertThat(status(other)).isEqualTo(LlmServiceState.STOPPED);

        lifecycle.start(other, ConflictResolution.START_ANYWAY);
        assertThat(status(ollama)).isEqualTo(LlmServiceState.STOPPED);
        assertThat(status(other)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void stillAsksAboutSharedDevicesAfterStoppingTheServiceWithTheSameUrlName() {
        runningServiceReachableAs("Ollama old", "ollama");
        runningServiceOn("Strata", fixture.gpu1.id());
        fixture.assign(ollama, fixture.gpu1.id());
        fixture.reachableAs(ollama, "ollama");

        assertThat(lifecycle.start(ollama, ConflictResolution.STOP_SAME_URL_NAME)).isInstanceOf(StartOutcome.DeviceConflict.class);
    }

    @Test
    void reportsRunningServicesThatShareADeviceAndStartsNothingWhenAsked() {
        LlmServiceId strata = runningServiceOn("Strata", fixture.gpu0.id(), fixture.gpu1.id());
        fixture.assign(ollama, fixture.gpu1.id());

        StartOutcome outcome = lifecycle.start(ollama, ConflictResolution.ASK);

        assertThat(outcome).isInstanceOfSatisfying(StartOutcome.DeviceConflict.class, conflict ->
                assertThat(conflict.running()).singleElement().satisfies(running -> {
                    assertThat(running.id()).isEqualTo(strata);
                    assertThat(running.sharedDevices()).extracting(LlmDevice::id).containsExactly(fixture.gpu1.id());
                }));
        assertThat(fixture.runtime.containerOf(ollama)).isEmpty();
    }

    @Test
    void stopsTheConflictingServicesWhenTheUserChoosesSo() {
        LlmServiceId strata = runningServiceOn("Strata", fixture.gpu1.id());
        fixture.assign(ollama, fixture.gpu1.id());

        lifecycle.start(ollama, ConflictResolution.STOP_CONFLICTING);

        assertThat(status(strata)).isEqualTo(LlmServiceState.STOPPED);
        assertThat(status(ollama)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void startsBesideTheConflictingServicesWhenTheUserChoosesSo() {
        LlmServiceId strata = runningServiceOn("Strata", LlmDeviceId.CPU);
        fixture.assign(ollama, LlmDeviceId.CPU);

        lifecycle.start(ollama, ConflictResolution.START_ANYWAY);

        assertThat(status(strata)).isEqualTo(LlmServiceState.RUNNING);
        assertThat(status(ollama)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void servicesWithoutSharedDevicesDoNotConflict() {
        runningServiceOn("Strata", fixture.gpu0.id());
        fixture.assign(ollama, fixture.gpu1.id());

        assertThat(lifecycle.start(ollama, ConflictResolution.ASK)).isInstanceOf(StartOutcome.Started.class);
    }

    @Test
    void requiresARestartAfterSettingsChangeAndAppliesThemByRecreatingTheContainer() {
        lifecycle.start(ollama, ConflictResolution.ASK);
        fixture.edit().submit(ollama, changes("Ollama", Set.of(), "16384", ""));

        assertThat(fixture.list().services().getFirst().status().restartRequired()).isTrue();
        assertThat(fixture.edit().editor(ollama).status().restartRequired()).isTrue();

        lifecycle.restart(ollama);

        ManagedContainer container = fixture.runtime.containerOf(ollama).orElseThrow();
        assertThat(fixture.runtime.specOf(container).environment()).containsEntry("CONTEXT", "16384");
        assertThat(fixture.runtime.createdContainers()).isEqualTo(2);
        assertThat(fixture.list().services().getFirst().status().restartRequired()).isFalse();
    }

    @Test
    void givesTheContainerAHostNameFromTheServiceName() {
        lifecycle.start(ollama, ConflictResolution.ASK);

        ManagedContainer container = fixture.runtime.containerOf(ollama).orElseThrow();
        assertThat(fixture.runtime.hostNamesOf(container)).containsExactly(new LlmServiceHostName("ollama"));
    }

    @Test
    void requiresARestartAfterARenameAndMovesTheHostName() {
        lifecycle.start(ollama, ConflictResolution.ASK);
        fixture.edit().submit(ollama, changes("Ollama big", Set.of(), "4096", ""));

        assertThat(fixture.list().services().getFirst().status().restartRequired()).isTrue();

        lifecycle.restart(ollama);

        ManagedContainer container = fixture.runtime.containerOf(ollama).orElseThrow();
        assertThat(fixture.runtime.hostNamesOf(container)).containsExactly(new LlmServiceHostName("ollama-big"));
    }

    @Test
    void showsARunningServiceAsStartingUntilItAnswers() {
        lifecycle.start(ollama, ConflictResolution.ASK);
        ManagedContainer container = fixture.runtime.containerOf(ollama).orElseThrow();
        fixture.readiness.silence(container.address());

        assertThat(status(ollama)).isEqualTo(LlmServiceState.STARTING);
        assertThat(fixture.edit().editor(ollama).status().isRunning()).isTrue();

        fixture.readiness.wakeUp(container.address());
        assertThat(status(ollama)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void remembersWhichServicesTheUserStartedAndStopped() {
        LlmServiceId strata = fixture.createService("Strata");

        lifecycle.start(ollama, ConflictResolution.ASK);
        lifecycle.start(strata, ConflictResolution.START_ANYWAY);
        lifecycle.stop(strata);

        assertThat(fixture.runState.running()).containsExactly(ollama);
    }

    @Test
    void remembersConflictingServicesItStoppedAsStopped() {
        LlmServiceId strata = runningServiceOn("Strata", fixture.gpu1.id());
        fixture.assign(ollama, fixture.gpu1.id());

        lifecycle.start(ollama, ConflictResolution.STOP_CONFLICTING);

        assertThat(fixture.runState.running()).containsExactly(ollama).doesNotContain(strata);
    }

    @Test
    void reusesTheStoppedContainerWhenNothingChanged() {
        lifecycle.start(ollama, ConflictResolution.ASK);
        lifecycle.stop(ollama);

        lifecycle.start(ollama, ConflictResolution.ASK);

        assertThat(fixture.runtime.createdContainers()).isEqualTo(1);
        assertThat(status(ollama)).isEqualTo(LlmServiceState.RUNNING);
    }

    @Test
    void refusesToStartWithAMissingDeviceOrWithoutItsPlugin() {
        fixture.assign(ollama, fixture.gpu1.id());
        fixture.discovery.remove(fixture.gpu1);

        assertThatThrownBy(() -> lifecycle.start(ollama, ConflictResolution.ASK))
                .isInstanceOf(LlmServiceCannotStartException.class).hasMessageContaining("missing");

        fixture.removeFakePlugin();
        assertThatThrownBy(() -> lifecycle.start(ollama, ConflictResolution.ASK))
                .isInstanceOf(LlmServiceCannotStartException.class);
    }

    @Test
    void externalServicesAreNotRunByMyai() {
        LlmServiceId external = fixture.create().create(new LlmServiceTypeId("fake-external"), new LlmServiceName("Remote"));

        assertThat(status(external)).isEqualTo(LlmServiceState.NOT_MANAGED);
        assertThatThrownBy(() -> lifecycle.start(external, ConflictResolution.ASK))
                .isInstanceOf(LlmServiceCannotStartException.class);
    }

    @Test
    void stillStopsAndRemovesTheContainerOfAServiceWhosePluginIsGone() {
        lifecycle.start(ollama, ConflictResolution.ASK);
        fixture.removeFakePlugin();

        lifecycle.stop(ollama);
        assertThat(status(ollama)).isEqualTo(LlmServiceState.STOPPED);

        fixture.remove().remove(ollama);
        assertThat(fixture.runtime.containers()).isEmpty();
    }

    private LlmServiceId runningServiceReachableAs(String name, String urlName) {
        LlmServiceId id = fixture.createService(name);
        fixture.reachableAs(id, urlName);
        lifecycle.start(id, ConflictResolution.START_ANYWAY);
        return id;
    }

    private LlmServiceId runningServiceOn(String name, LlmDeviceId... devices) {
        LlmServiceId id = fixture.createService(name);
        fixture.assign(id, devices);
        lifecycle.start(id, ConflictResolution.START_ANYWAY);
        return id;
    }

    private LlmServiceState status(LlmServiceId id) {
        return fixture.list().services().stream().filter(service -> service.id().equals(id)).findFirst()
                .orElseThrow().status().state();
    }

    private LlmServiceChanges changes(String name, Set<LlmDeviceId> devices, String context, String token) {
        return new LlmServiceChanges(new LlmServiceName(name), devices,
                Map.of("context", List.of(context), "token", List.of(token)));
    }
}
