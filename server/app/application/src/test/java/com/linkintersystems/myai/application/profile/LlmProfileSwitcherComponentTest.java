package com.linkintersystems.myai.application.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.profile.LlmProfileChoice;
import com.linkintersystems.myai.port.in.profile.LlmProfileDraft;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchStep;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchStepState;
import com.linkintersystems.myai.port.in.profile.LlmProfilesSwitchedOffException;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.ConflictingService;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.util.List;
import java.util.Map;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LlmProfileSwitcherComponentTest {

    private final LlmProfileSwitchFixture fixture = new LlmProfileSwitchFixture();
    private final LlmProfileSwitcher switcher = fixture.switcher;
    private final LlmServiceId ollama = fixture.managed("ollama", "Ollama");
    private final LlmServiceId big = fixture.managed("big", "Big model");
    private final LlmServiceId remote = fixture.external("remote", "Remote");
    private final LlmServiceId cloud = fixture.external("cloud", "Cloud");
    private final RoutingStrategyId payload = fixture.strategy("payload", "Payload");

    @Test
    void freesTheServicesOutsideTheProfileThenStartsItsServicesThenActivatesItsRoutingStrategy() {
        fixture.start(ollama);
        fixture.externalActivation.deactivate(cloud);
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), big, cloud);

        LlmProfileSwitch run = switcher.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::state).containsExactly(
                tuple("Stop Ollama", LlmProfileSwitchStepState.DONE),
                tuple("Deactivate Remote", LlmProfileSwitchStepState.DONE),
                tuple("Start Big model", LlmProfileSwitchStepState.DONE),
                tuple("Activate Cloud", LlmProfileSwitchStepState.DONE),
                tuple("Activate the routing strategy Payload", LlmProfileSwitchStepState.DONE));
        assertThat(run.running()).isFalse();
        assertThat(run.failed()).isFalse();
        assertThat(fixture.isRunning(ollama)).isFalse();
        assertThat(fixture.isRunning(big)).isTrue();
        assertThat(fixture.isActive(remote)).isFalse();
        assertThat(fixture.isActive(cloud)).isTrue();
        assertThat(fixture.activeStrategy()).contains(payload);
        assertThat(fixture.activeProfile()).contains(coding);
        assertThat(switcher.progress()).contains(run);
    }

    @Test
    void leavesServicesThatAreAlreadyRightUntouchedAndKeepsARestartRequiredMemberRunning() {
        fixture.start(big);
        ManagedContainer before = fixture.runtime.containerOf(big).orElseThrow();
        LlmService stored = fixture.services.find(big).orElseThrow();
        fixture.services.save(stored.configured(stored.name(), Map.of("context", "8192"), stored.devices()));
        fixture.externalActivation.deactivate(cloud);
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), big, remote);

        LlmProfileSwitch run = switcher.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description).containsExactly("Activate the routing strategy Payload");
        assertThat(fixture.runtime.containerOf(big)).contains(before);
        assertThat(fixture.runtime.createdContainers()).isEqualTo(1);
        assertThat(fixture.isActive(cloud)).isFalse();
    }

    @Test
    void reportsAFailedStepRunsTheRemainingStepsAndKeepsTheProfileActive() {
        LlmServiceId gone = fixture.ofUnknownType("gone", "Gone");
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), gone, ollama);

        LlmProfileSwitch run = switcher.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::failure).containsExactly(
                tuple("Deactivate Cloud", Optional.empty()),
                tuple("Deactivate Remote", Optional.empty()),
                tuple("Start Gone", Optional.of("No plugin provides the type gone of Gone")),
                tuple("Start Ollama", Optional.empty()),
                tuple("Activate the routing strategy Payload", Optional.empty()));
        assertThat(run.failed()).isTrue();
        assertThat(fixture.isRunning(ollama)).isTrue();
        assertThat(fixture.activeStrategy()).contains(payload);
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void reportsAStepFailingWithAnErrorAndFinishesTheSwitch() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), ollama);
        LlmProfileSwitcher crashing = switcherWith(fixture.activations, new CrashingRouting(), Runnable::run);

        LlmProfileSwitch run = crashing.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::failure).endsWith(
                tuple("Activate the routing strategy Payload", Optional.of("plugin class missing")));
        assertThat(run.running()).isFalse();
        assertThat(crashing.switchTo(Optional.empty())).isEmpty();
    }

    @Test
    void failsEveryStepOfASwitchTheBackgroundRejects() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), ollama);
        LlmProfileSwitcher rejecting = switcherWith(fixture.activations, fixture.routing, task -> {
            throw new RejectedExecutionException("shutting down");
        });

        LlmProfileSwitch run = rejecting.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).isNotEmpty().extracting(LlmProfileSwitchStep::failure).containsOnly(Optional.of("shutting down"));
        assertThat(rejecting.inProgress()).isEmpty();
        assertThat(fixture.isRunning(ollama)).isFalse();
    }

    @Test
    void keepsTheActiveProfileWhenTheSwitchCannotBePlanned() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        LlmProfileSwitcher unplannable = switcherWith(new UnreadableActivations(), fixture.routing, Runnable::run);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> unplannable.switchTo(Optional.of(coding)))
                .withMessage("unreadable");

        assertThat(fixture.activeProfile()).isEmpty();
        assertThat(unplannable.progress()).isEmpty();
    }

    @Test
    void stopsAnUnknownTypeServiceOutsideTheProfile() {
        fixture.start(ollama);
        LlmService stored = fixture.services.find(ollama).orElseThrow();
        fixture.services.save(new LlmService(stored.id(), stored.name(), new LlmServiceTypeId("gone"),
                stored.settings(), stored.devices()));
        LlmProfileId empty = fixture.profile("off", "Everything off", Optional.empty());

        LlmProfileSwitch run = switcher.switchTo(Optional.of(empty)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description).contains("Stop Ollama");
        assertThat(fixture.isRunning(ollama)).isFalse();
    }

    @Test
    void anEmptyProfileDeactivatesTheRouter() {
        fixture.start(ollama);
        fixture.routing.activate(payload);
        LlmProfileId empty = fixture.profile("off", "Everything off", Optional.empty());

        LlmProfileSwitch run = switcher.switchTo(Optional.of(empty)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description)
                .containsExactly("Deactivate Cloud", "Stop Ollama", "Deactivate Remote", "Deactivate the router");
        assertThat(fixture.activeStrategy()).isEmpty();
        assertThat(fixture.activeProfile()).contains(empty);
    }

    @Test
    void noActiveProfileChangesNothingAndStartsNoRun() {
        fixture.start(ollama);
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        fixture.profiles.save(fixture.profiles.load().activated(coding));

        assertThat(switcher.switchTo(Optional.empty())).isEmpty();

        assertThat(switcher.progress()).isEmpty();
        assertThat(fixture.activeProfile()).isEmpty();
        assertThat(fixture.isRunning(ollama)).isTrue();
        assertThat(fixture.isActive(remote)).isTrue();
    }

    @Test
    void rejectsEverySwitchWhileOneRunsAndTellsForWhichProfileItRuns() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        LlmProfileId agents = fixture.profile("agents", "Agents", Optional.empty(), big);
        fixture.background.hold();

        LlmProfileSwitch started = switcher.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(started.running()).isTrue();
        assertThat(started.steps()).extracting(LlmProfileSwitchStep::state).containsOnly(LlmProfileSwitchStepState.PENDING);
        assertThat(switcher.inProgress()).hasValueSatisfying(run -> assertThat(run.profileName()).isEqualTo(new LlmProfileName("Coding")));
        assertThatExceptionOfType(SwitchInProgressException.class).isThrownBy(() -> switcher.switchTo(Optional.of(agents)))
                .withMessage("A switch to the LLM profile Coding is in progress");
        assertThatExceptionOfType(SwitchInProgressException.class).isThrownBy(() -> switcher.switchTo(Optional.empty()));
        assertThat(fixture.activeProfile()).contains(coding);

        fixture.background.release();

        assertThat(switcher.inProgress()).isEmpty();
        assertThat(switcher.progress()).hasValueSatisfying(run -> assertThat(run.running()).isFalse());
        assertThat(switcher.switchTo(Optional.of(agents))).isPresent();
        assertThat(fixture.isRunning(big)).isTrue();
        assertThat(fixture.isRunning(ollama)).isFalse();
    }

    @Test
    void savingTheActiveProfileAppliesItAgain() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        LlmProfileId agents = fixture.profile("agents", "Agents", Optional.empty());
        switcher.switchTo(Optional.of(coding));

        Optional<LlmProfileSwitch> applied = fixture.profilesPort.edit(coding,
                new LlmProfileDraft(new LlmProfileName("Coding"), Set.of(ollama, big), Optional.empty()));
        Optional<LlmProfileSwitch> notApplied = fixture.profilesPort.edit(agents,
                new LlmProfileDraft(new LlmProfileName("Agents"), Set.of(remote), Optional.empty()));

        assertThat(applied).hasValueSatisfying(run -> assertThat(run.steps()).extracting(LlmProfileSwitchStep::description)
                .containsExactly("Start Big model", "Deactivate the router"));
        assertThat(notApplied).isEmpty();
        assertThat(fixture.isRunning(big)).isTrue();
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void savingTheActiveProfileIsRejectedWhileASwitchRuns() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        fixture.background.hold();
        switcher.switchTo(Optional.of(coding));

        assertThatExceptionOfType(SwitchInProgressException.class).isThrownBy(() -> fixture.profilesPort.edit(coding,
                new LlmProfileDraft(new LlmProfileName("Renamed"), Set.of(), Optional.empty())));
        assertThat(fixture.profiles.load().find(coding)).hasValueSatisfying(profile ->
                assertThat(profile.name()).isEqualTo(new LlmProfileName("Coding")));
    }

    @Test
    void theActiveProfileOutlivesTheSwitcherWithoutBeingAppliedAgain() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        fixture.background.hold();
        switcher.switchTo(Optional.of(coding));
        fixture.background.release();
        fixture.runtime.stop(fixture.runtime.containerOf(ollama).orElseThrow());

        LlmProfileSwitcher restarted = new LlmProfileSwitcher(fixture.profiles, fixture.services, fixture.types, fixture.runtime,
                fixture.activations, fixture.router, new SwitchOperations(fixture.lifecycle, fixture.externalActivation, fixture.routing),
                Runnable::run);

        assertThat(restarted.progress()).isEmpty();
        assertThat(restarted.choices().profiles()).extracting(LlmProfileChoice::name, LlmProfileChoice::active)
                .containsExactly(tuple(new LlmProfileName("Coding"), true));
        assertThat(fixture.isRunning(ollama)).isFalse();
    }

    @Test
    void startsTwoMembersSharingADeviceAndFirstStopsANonMemberHoldingIt() {
        LlmDeviceId gpu = fixture.gpu("0000:03:00.0");
        LlmServiceId holder = fixture.managedOn("holder", "Holder", gpu);
        LlmServiceId first = fixture.managedOn("first", "First", gpu);
        LlmServiceId second = fixture.managedOn("second", "Second", gpu);
        fixture.start(holder);
        LlmProfileId shared = fixture.profile("shared", "Shared", Optional.empty(), first, second, remote, cloud);

        LlmProfileSwitch run = switcher.switchTo(Optional.of(shared)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::state).containsExactly(
                tuple("Stop Holder", LlmProfileSwitchStepState.DONE),
                tuple("Start First", LlmProfileSwitchStepState.DONE),
                tuple("Start Second", LlmProfileSwitchStepState.DONE),
                tuple("Deactivate the router", LlmProfileSwitchStepState.DONE));
        assertThat(fixture.isRunning(holder)).isFalse();
        assertThat(fixture.isRunning(first)).isTrue();
        assertThat(fixture.isRunning(second)).isTrue();
    }

    @Test
    void reportsAStartTheLifecycleAnswersWithAConflict() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama, remote, cloud);
        LlmProfileSwitcher conflicting = new LlmProfileSwitcher(fixture.profiles, fixture.services, fixture.types, fixture.runtime,
                fixture.activations, fixture.router, new SwitchOperations(new ConflictingLifecycle(), fixture.externalActivation,
                fixture.routing), Runnable::run);

        LlmProfileSwitch run = conflicting.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::failure).containsExactly(
                tuple("Start Ollama", Optional.of("Ollama conflicts with a running LLM service")),
                tuple("Deactivate the router", Optional.empty()));
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void reportsARoutingStrategyOfAnUnknownTypeAndKeepsTheProfileActive() {
        RoutingStrategyId gone = fixture.strategyOfType("gone", "Gone", "gone");
        fixture.start(ollama);
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(gone), big, remote, cloud);

        LlmProfileSwitch run = switcher.switchTo(Optional.of(coding)).orElseThrow();

        assertThat(run.steps()).extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::state).containsExactly(
                tuple("Stop Ollama", LlmProfileSwitchStepState.DONE),
                tuple("Start Big model", LlmProfileSwitchStepState.DONE),
                tuple("Activate the routing strategy Gone", LlmProfileSwitchStepState.FAILED));
        assertThat(run.steps().getLast().failure()).contains("No plugin provides the routing strategy type gone");
        assertThat(fixture.activeStrategy()).isEmpty();
        assertThat(fixture.activeProfile()).contains(coding);
    }

    @Test
    void reportsTheRunningStepWithTheEarlierOnesDoneAndTheLaterOnesPending() {
        fixture.start(ollama);
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.of(payload), big, remote, cloud);
        ProgressCapturingLifecycle capturing = new ProgressCapturingLifecycle();
        LlmProfileSwitcher observed = new LlmProfileSwitcher(fixture.profiles, fixture.services, fixture.types, fixture.runtime,
                fixture.activations, fixture.router, new SwitchOperations(capturing, fixture.externalActivation, fixture.routing),
                Runnable::run);
        capturing.observe(observed);

        observed.switchTo(Optional.of(coding));

        assertThat(capturing.capturedAtStart()).hasValueSatisfying(run -> assertThat(run.steps())
                .extracting(LlmProfileSwitchStep::description, LlmProfileSwitchStep::state).containsExactly(
                        tuple("Stop Ollama", LlmProfileSwitchStepState.DONE),
                        tuple("Start Big model", LlmProfileSwitchStepState.RUNNING),
                        tuple("Activate the routing strategy Payload", LlmProfileSwitchStepState.PENDING)));
        assertThat(observed.progress()).hasValueSatisfying(run -> assertThat(run.running()).isFalse());
    }

    @Test
    void rejectsASwitchToAnUnknownProfile() {
        LlmProfileId unknown = new LlmProfileId("gone");

        assertThatExceptionOfType(LlmProfileNotFoundException.class).isThrownBy(() -> switcher.switchTo(Optional.of(unknown)));

        assertThat(fixture.activeProfile()).isEmpty();
        assertThat(switcher.progress()).isEmpty();
    }

    @Test
    void switchingTheFeatureOffClearsTheActiveProfileWithoutStoppingAnything() {
        LlmProfileId coding = fixture.profile("coding", "Coding", Optional.empty(), ollama);
        switcher.switchTo(Optional.of(coding));

        fixture.profilesPort.enable(false);

        assertThat(fixture.activeProfile()).isEmpty();
        assertThat(fixture.isRunning(ollama)).isTrue();
        assertThat(switcher.choices().enabled()).isFalse();
        assertThatExceptionOfType(LlmProfilesSwitchedOffException.class).isThrownBy(() -> switcher.switchTo(Optional.of(coding)));
    }

    @Test
    void offersTheProfilesByNameWithTheActiveOne() {
        LlmProfileId coding = fixture.profile("coding", "coding", Optional.empty());
        fixture.profile("agents", "Agents", Optional.empty());
        switcher.switchTo(Optional.of(coding));

        assertThat(switcher.choices().profiles()).extracting(choice -> choice.name().value(), LlmProfileChoice::active)
                .containsExactly(tuple("Agents", false), tuple("coding", true));
        assertThat(switcher.choices().noneActive()).isFalse();
    }
    private LlmProfileSwitcher switcherWith(ExternalServiceActivationRepositoryPort activations, ActivateRoutingStrategyPort routing,
            Executor background) {
        return new LlmProfileSwitcher(fixture.profiles, fixture.services, fixture.types, fixture.runtime, activations, fixture.router,
                new SwitchOperations(fixture.lifecycle, fixture.externalActivation, routing), background);
    }

    private final class ConflictingLifecycle implements LlmServiceLifecyclePort {

        @Override
        public StartOutcome start(LlmServiceId id, ConflictResolution resolution) {
            return new StartOutcome.DeviceConflict(List.of(new ConflictingService(big, new LlmServiceName("Big model"), List.of())));
        }

        @Override
        public void stop(LlmServiceId id) {
            fixture.lifecycle.stop(id);
        }

        @Override
        public void restart(LlmServiceId id) {
            fixture.lifecycle.restart(id);
        }
    }

    private final class ProgressCapturingLifecycle implements LlmServiceLifecyclePort {

        private LlmProfileSwitcher observed;
        private Optional<LlmProfileSwitch> capturedAtStart = Optional.empty();

        void observe(LlmProfileSwitcher switcher) {
            observed = switcher;
        }

        Optional<LlmProfileSwitch> capturedAtStart() {
            return capturedAtStart;
        }

        @Override
        public StartOutcome start(LlmServiceId id, ConflictResolution resolution) {
            capturedAtStart = observed.progress();
            return fixture.lifecycle.start(id, resolution);
        }

        @Override
        public void stop(LlmServiceId id) {
            fixture.lifecycle.stop(id);
        }

        @Override
        public void restart(LlmServiceId id) {
            fixture.lifecycle.restart(id);
        }
    }

    private static final class CrashingRouting implements ActivateRoutingStrategyPort {

        @Override
        public void activate(RoutingStrategyId strategy) {
            throw new LinkageError("plugin class missing");
        }

        @Override
        public void deactivate() {
            throw new LinkageError("plugin class missing");
        }
    }

    private static final class UnreadableActivations implements ExternalServiceActivationRepositoryPort {

        @Override
        public InactiveExternalServices load() {
            throw new IllegalStateException("unreadable");
        }

        @Override
        public void save(InactiveExternalServices inactive) {
            throw new IllegalStateException("unreadable");
        }
    }
}
