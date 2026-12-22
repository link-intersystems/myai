package com.linkintersystems.myai.application.modelmanager;

import static com.linkintersystems.myai.application.modelmanager.ModelManagerFixture.ALICE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.modelmanager.StorageSpace;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.port.in.modelmanager.InstalledModelView;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchView;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerUnavailableException;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerView;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationId;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationOutcome;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationState;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationView;
import com.linkintersystems.myai.port.in.modelmanager.OperationSite;
import com.linkintersystems.myai.port.out.container.TaskNetwork;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ModelManagerPortImplementorComponentTest {

    private final ModelManagerFixture fixture = new ModelManagerFixture();

    @AfterEach
    void close() {
        fixture.close();
    }

    @Test
    void listsTheInstalledModelsOfAStoppedServiceInANetworkedTaskContainerWithoutDevices() {
        fixture.storage.put("selected", true);
        fixture.storage.put("half", false);

        fixture.manager.open(fixture.service);
        ModelManagerView view = fixture.awaitIdle();

        assertThat(view.running()).isFalse();
        assertThat(view.models()).containsExactlyInAnyOrder(new InstalledModelView("selected", 4096, true, true, false),
                new InstalledModelView("half", 4096, false, false, false));
        assertThat(view.space()).contains(new StorageSpace(100 * 1024, 400 * 1024, 1000 * 1024));
        assertThat(view.suggestions()).containsExactly("small", "large");
        ContainerSpec task = fixture.runtime.tasksOf(fixture.service).getFirst();
        assertThat(task.entrypoint()).containsExactly("list");
        assertThat(task.deviceNodes()).isEmpty();
        assertThat(task.groups()).isEmpty();
        assertThat(task.volumes()).isNotEmpty();
        assertThat(fixture.runtime.taskNetworksOf(fixture.service)).containsOnly(TaskNetwork.SERVICES);
    }

    @Test
    void showsWhyListingFailedUntilItSucceeds() {
        fixture.storage.failLists();

        fixture.manager.open(fixture.service);

        assertThat(fixture.awaitIdle().listingProblem()).containsExactly("connection refused", "exit code 1");
    }

    @Test
    void listsByExecWhileTheServiceRuns() {
        fixture.storage.put("selected", true);
        fixture.start();

        fixture.manager.open(fixture.service);
        ModelManagerView view = fixture.awaitIdle();

        assertThat(view.running()).isTrue();
        assertThat(view.models()).extracting(InstalledModelView::name).containsExactly("selected");
        assertThat(fixture.storage.commands()).contains("EXEC list").noneMatch(command -> command.startsWith("TASK"));
    }

    @Test
    void installsAModelWithProgressAndListsItAfterwards() {
        fixture.storage.holdInstalls();

        ModelOperationOutcome outcome = fixture.manager.install(fixture.service, " small ", ALICE);

        assertThat(outcome).isInstanceOf(ModelOperationOutcome.Queued.class);
        ModelOperationView running = fixture.awaitView(view -> view.operations().stream()
                .anyMatch(operation -> operation.fraction().isPresent())).operations().getFirst();
        assertThat(running.state()).isEqualTo(ModelOperationState.RUNNING);
        assertThat(running.site()).contains(OperationSite.TASK_CONTAINER);
        assertThat(running.fraction()).contains(0.5);
        assertThat(running.startedBy()).isEqualTo("alice");
        assertThat(running.text()).isEqualTo("running in a task container");
        fixture.storage.releaseInstalls();
        ModelManagerView done = fixture.awaitIdle();
        assertThat(done.operations()).isEmpty();
        assertThat(done.models()).extracting(InstalledModelView::name).containsExactly("small");
        assertThat(fixture.manager.installedModels(fixture.service)).containsExactly("small");
    }

    @Test
    void refusesInvalidNamesAndModelsThatAreInstalledOrQueued() {
        fixture.storage.put("small", true);
        fixture.manager.open(fixture.service);
        fixture.awaitIdle();
        fixture.storage.holdInstalls();

        assertThat(fixture.manager.install(fixture.service, "two words", ALICE))
                .isEqualTo(new ModelOperationOutcome.Refused("A model name has no spaces"));
        assertThat(fixture.manager.install(fixture.service, "small", ALICE))
                .isEqualTo(new ModelOperationOutcome.Refused("Already installed."));
        fixture.manager.install(fixture.service, "large", ALICE);
        assertThat(fixture.manager.install(fixture.service, "large", ALICE))
                .isEqualTo(new ModelOperationOutcome.Refused("Already queued."));
        fixture.storage.releaseInstalls();
    }

    @Test
    void runsOneOperationAtATimeAndCancelsAWaitingOne() {
        fixture.storage.holdInstalls();
        fixture.manager.install(fixture.service, "small", ALICE);
        ModelOperationId second = queued(fixture.manager.install(fixture.service, "large", ALICE));
        fixture.awaitCommand("TASK install small");

        assertThat(fixture.manager.status(fixture.service).operations()).extracting(ModelOperationView::state)
                .containsExactly(ModelOperationState.RUNNING, ModelOperationState.WAITING);
        fixture.manager.cancel(fixture.service, second);
        fixture.storage.releaseInstalls();

        fixture.awaitIdle();
        assertThat(fixture.storage.commands()).doesNotContain("TASK install large");
        assertThat(fixture.storage.mostCommandsAtOnce()).isEqualTo(1);
    }

    @Test
    void cancelsARunningInstallAndRunsItAgainWhenInstalledAgain() {
        fixture.storage.holdInstalls();
        ModelOperationId install = queued(fixture.manager.install(fixture.service, "small", ALICE));
        fixture.awaitCommand("TASK install small");

        fixture.manager.cancel(fixture.service, install);
        ModelManagerView cancelled = fixture.awaitIdle();

        assertThat(cancelled.operations()).isEmpty();
        assertThat(cancelled.model("small")).map(InstalledModelView::complete).contains(false);
        fixture.storage.releaseInstalls();
        fixture.manager.install(fixture.service, "small", ALICE);
        assertThat(fixture.awaitIdle().model("small")).map(InstalledModelView::complete).contains(true);
    }

    @Test
    void keepsTheLastOutputLinesOfAFailedInstallUntilDismissed() {
        fixture.storage.failInstalls(1);
        fixture.manager.install(fixture.service, "small", ALICE);

        ModelOperationView failed = fixture.awaitView(view -> !view.operations().isEmpty()
                && view.operations().getFirst().state() == ModelOperationState.FAILED).operations().getFirst();

        assertThat(failed.lastLines()).containsExactly("error: no space left on device", "exit code 1");
        fixture.manager.dismiss(fixture.service, failed.id());
        assertThat(fixture.manager.status(fixture.service).operations()).isEmpty();
    }

    @Test
    void handsARunningInstallOverToTheServiceWhenItStartsAndBackWhenItStops() {
        fixture.storage.holdInstalls();
        fixture.manager.install(fixture.service, "small", ALICE);
        fixture.awaitCommand("TASK install small");

        fixture.start();
        fixture.awaitCommand("EXEC install small");
        fixture.lifecycle().stop(fixture.service);
        fixture.awaitView(view -> view.operations().stream()
                .anyMatch(operation -> operation.site().equals(Optional.of(OperationSite.TASK_CONTAINER))));
        fixture.storage.releaseInstalls();

        assertThat(fixture.awaitIdle().model("small")).map(InstalledModelView::complete).contains(true);
        assertThat(fixture.storage.commands()).filteredOn(command -> command.contains("install"))
                .containsExactly("TASK install small", "EXEC install small", "TASK install small");
        assertThat(fixture.storage.mostCommandsAtOnce()).isEqualTo(1);
    }

    @Test
    void refusesToRemoveTheSelectedModel() {
        assertThat(fixture.manager.remove(fixture.service, "selected", true, ALICE))
                .isEqualTo(new ModelOperationOutcome.Refused("selected; choose another model first"));
    }

    @Test
    void removesAModelARouteUsesOnlyAfterConfirmation() {
        fixture.storage.put("small", true);
        fixture.routeTo("small");

        assertThat(fixture.manager.remove(fixture.service, "small", false, ALICE))
                .isEqualTo(new ModelOperationOutcome.NeedsConfirmation(false, List.of("Coding")));
        assertThat(fixture.manager.remove(fixture.service, "small", true, ALICE))
                .isInstanceOf(ModelOperationOutcome.Queued.class);

        fixture.awaitIdle();
        assertThat(fixture.storage.has("small")).isFalse();
    }

    @Test
    void listsTheSwitchOfEveryServiceWithAModelManager() {
        assertThat(fixture.switchPort.switches()).extracting(ModelManagerSwitchView::service, ModelManagerSwitchView::on)
                .containsExactly(tuple(fixture.service, true));

        fixture.switchPort.switchOff(fixture.service);

        assertThat(fixture.switchPort.switches()).extracting(ModelManagerSwitchView::on).containsExactly(false);
    }

    @Test
    void switchingOffCancelsTheOperationsAndHidesTheModelManager() {
        fixture.storage.holdInstalls();
        fixture.manager.install(fixture.service, "small", ALICE);
        fixture.manager.install(fixture.service, "large", ALICE);
        fixture.awaitCommand("TASK install small");

        fixture.switchPort.switchOff(fixture.service);

        assertThat(fixture.manager.isAvailable(fixture.service)).isFalse();
        assertThat(fixture.switchPort.isOn(fixture.service)).isFalse();
        assertThatThrownBy(() -> fixture.manager.status(fixture.service)).isInstanceOf(ModelManagerUnavailableException.class);
        assertThat(fixture.manager.installedModels(fixture.service)).isEmpty();
        fixture.switchPort.switchOn(fixture.service);
        assertThat(fixture.awaitIdle().operations()).isEmpty();
        assertThat(fixture.storage.commands()).doesNotContain("TASK install large");
    }

    @Test
    void deletingTheServiceCancelsItsOperations() {
        fixture.storage.holdInstalls();
        fixture.manager.install(fixture.service, "small", ALICE);
        fixture.manager.install(fixture.service, "large", ALICE);
        fixture.awaitCommand("TASK install small");

        fixture.removal().remove(fixture.service);

        assertThat(fixture.manager.isAvailable(fixture.service)).isFalse();
        assertThat(fixture.storage.commands()).doesNotContain("TASK install large");
    }

    @Test
    void removesLeftoverTaskContainers() {
        new LeftoverModelTasks(fixture.runtime).remove();

        assertThat(fixture.runtime.removedTasks()).isEqualTo(1);
    }

    private ModelOperationId queued(ModelOperationOutcome outcome) {
        return ((ModelOperationOutcome.Queued) outcome).operation();
    }
}
