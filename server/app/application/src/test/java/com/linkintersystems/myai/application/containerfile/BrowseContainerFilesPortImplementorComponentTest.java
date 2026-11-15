package com.linkintersystems.myai.application.containerfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesState;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesView;
import com.linkintersystems.myai.port.in.containerfile.DirectoryView;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerFilesPortMock;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BrowseContainerFilesPortImplementorComponentTest {

    private static final ContainerPath LOGS = new ContainerPath("/workspace/logs");

    private final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    private final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    private final ContainerFilesPortMock files = new ContainerFilesPortMock();
    private final ContainerFilesSettingsRepositoryPortMock settings = new ContainerFilesSettingsRepositoryPortMock();
    private final BrowseContainerFilesPortImplementor browse = new BrowseContainerFilesPortImplementor(repository, runtime,
            files, settings);
    private final LlmServiceId strata = new LlmServiceId("strata-gpu0");

    BrowseContainerFilesPortImplementorComponentTest() {
        repository.save(new LlmService(strata, new LlmServiceName("Strata GPU0"), new LlmServiceTypeId("strata"), Map.of(),
                new DeviceAssignment(Set.of())));
    }

    @Test
    void listsDirectoriesFirstThenFilesByNameAndPreviewsTheSelectedFile() {
        ManagedContainer container = runningContainer();
        files.putDirectory(container.containerId(), LOGS, new DirectoryListing(List.of(
                file("server.log"), directory("old"), file("crash.txt")), true));
        files.putFile(container.containerId(), LOGS.resolve("server.log"), "model loaded\n".getBytes(StandardCharsets.UTF_8));

        ContainerFilesView view = browse.browse(strata, LOGS, Optional.of("server.log"), PreviewPart.TAIL);

        assertThat(view.state()).isEqualTo(ContainerFilesState.RUNNING);
        assertThat(view.name()).isEqualTo(new LlmServiceName("Strata GPU0"));
        assertThat(view.listing()).isInstanceOfSatisfying(DirectoryView.Listed.class, listed -> {
            assertThat(listed.entries()).extracting(ContainerFileEntry::name).containsExactly("old", "crash.txt", "server.log");
            assertThat(listed.hiddenEntries()).isZero();
            assertThat(listed.complete()).isTrue();
        });
        assertThat(view.file()).hasValueSatisfying(file -> {
            assertThat(file.path()).isEqualTo(new ContainerPath("/workspace/logs/server.log"));
            assertThat(file.preview()).isEqualTo(new FilePreview.Text("model loaded\n", PreviewPart.TAIL, 13, false));
        });
    }

    @Test
    void showsAtMostTheConfiguredNumberOfEntriesAndCountsTheRest() {
        ManagedContainer container = runningContainer();
        settings.save(new ContainerFilesSettings(true, ContainerFilesSettings.DEFAULTS.budget(), 256 * 1024, 100));
        files.putDirectory(container.containerId(), LOGS, new DirectoryListing(
                IntStream.range(0, 130).mapToObj(i -> file("blob-" + (1000 + i))).toList(), false));

        ContainerFilesView view = browse.browse(strata, LOGS, Optional.empty(), PreviewPart.TAIL);

        assertThat(view.listing()).isInstanceOfSatisfying(DirectoryView.Listed.class, listed -> {
            assertThat(listed.entries()).hasSize(100).first().extracting(ContainerFileEntry::name).isEqualTo("blob-1000");
            assertThat(listed.hiddenEntries()).isEqualTo(30);
            assertThat(listed.complete()).isFalse();
        });
        assertThat(view.file()).isEmpty();
    }

    @Test
    void readsTheStartOfAFileWhenItsTailIsBeyondTheReadBudget() {
        ManagedContainer container = stoppedContainer();
        files.putDirectory(container.containerId(), LOGS, new DirectoryListing(List.of(file("server.log")), true));
        byte[] log = "x".repeat(300 * 1024).getBytes(StandardCharsets.UTF_8);
        files.putFileWhoseTailIsBeyondTheBudget(container.containerId(), LOGS.resolve("server.log"), log);

        ContainerFilesView view = browse.browse(strata, LOGS, Optional.of("server.log"), PreviewPart.TAIL);

        assertThat(view.state()).isEqualTo(ContainerFilesState.STOPPED);
        assertThat(view.file()).hasValueSatisfying(file -> {
            assertThat(file.requested()).isEqualTo(PreviewPart.TAIL);
            assertThat(file.preview()).isInstanceOfSatisfying(FilePreview.Text.class, text -> {
                assertThat(text.part()).isEqualTo(PreviewPart.HEAD);
                assertThat(text.content()).hasSize(256 * 1024);
                assertThat(text.truncated()).isTrue();
            });
        });
    }

    @Test
    void reportsAMissingDirectoryAndAMissingFileAsStatesOfThePage() {
        ManagedContainer container = runningContainer();
        files.putDirectory(container.containerId(), LOGS, new DirectoryListing(List.of(), true));

        assertThat(browse.browse(strata, new ContainerPath("/nope"), Optional.empty(), PreviewPart.TAIL).listing())
                .isInstanceOf(DirectoryView.NotFound.class);
        assertThat(browse.browse(strata, LOGS, Optional.of("gone.log"), PreviewPart.TAIL).file())
                .hasValueSatisfying(file -> assertThat(file.preview()).isInstanceOf(FilePreview.Unreadable.class));
    }

    @Test
    void opensAPathToAFileInItsDirectoryWithThatFileSelected() {
        ManagedContainer container = runningContainer();
        files.putDirectory(container.containerId(), LOGS, new DirectoryListing(List.of(file("server.log")), true));
        files.putFile(container.containerId(), LOGS.resolve("server.log"), "ok\n".getBytes(StandardCharsets.UTF_8));

        ContainerFilesView view = browse.browse(strata, LOGS.resolve("server.log"), Optional.empty(), PreviewPart.TAIL);

        assertThat(view.directory()).isEqualTo(LOGS);
        assertThat(view.listing()).isInstanceOf(DirectoryView.Listed.class);
        assertThat(view.file()).hasValueSatisfying(file -> assertThat(file.path()).isEqualTo(LOGS.resolve("server.log")));
    }

    @Test
    void aServiceWithoutAContainerHasNoFiles() {
        ContainerFilesView view = browse.browse(strata, ContainerPath.ROOT, Optional.of("x"), PreviewPart.TAIL);

        assertThat(view.state()).isEqualTo(ContainerFilesState.NO_CONTAINER);
        assertThat(view.listing()).isInstanceOf(DirectoryView.NoContainer.class);
        assertThat(view.file()).isEmpty();
    }

    @Test
    void refusesWhenSwitchedOffOrTheServiceIsUnknown() {
        assertThatThrownBy(() -> browse.browse(new LlmServiceId("gone"), ContainerPath.ROOT, Optional.empty(), PreviewPart.TAIL))
                .isInstanceOf(LlmServiceNotFoundException.class);

        settings.save(new ContainerFilesSettings(false, ContainerFilesSettings.DEFAULTS.budget(), 256 * 1024, 1000));

        assertThatThrownBy(() -> browse.browse(strata, ContainerPath.ROOT, Optional.empty(), PreviewPart.TAIL))
                .isInstanceOf(ContainerFilesDisabledException.class);
    }

    private ManagedContainer runningContainer() {
        ManagedContainer container = stoppedContainer();
        runtime.start(container);
        return container;
    }

    private ManagedContainer stoppedContainer() {
        return runtime.create(strata, List.of(), "f1", new ContainerSpec.Builder("strata:1", 8000).build(), Optional.empty());
    }

    private ContainerFileEntry file(String name) {
        return new ContainerFileEntry(name, ContainerFileKind.FILE, 12, Instant.parse("2026-11-14T09:41:00Z"), Optional.empty());
    }

    private ContainerFileEntry directory(String name) {
        return new ContainerFileEntry(name, ContainerFileKind.DIRECTORY, 0, Instant.parse("2026-11-14T09:41:00Z"), Optional.empty());
    }
}
