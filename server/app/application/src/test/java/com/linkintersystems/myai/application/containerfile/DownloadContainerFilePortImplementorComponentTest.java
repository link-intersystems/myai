package com.linkintersystems.myai.application.containerfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.port.in.containerfile.ContainerFileNotFoundException;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerFilesPortMock;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DownloadContainerFilePortImplementorComponentTest {

    private static final ContainerPath LOG = new ContainerPath("/workspace/logs/server.log");

    private final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    private final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    private final ContainerFilesPortMock files = new ContainerFilesPortMock();
    private final ContainerFilesSettingsRepositoryPortMock settings = new ContainerFilesSettingsRepositoryPortMock();
    private final DownloadContainerFilePortImplementor download = new DownloadContainerFilePortImplementor(repository,
            runtime, files, settings);
    private final LlmServiceId strata = new LlmServiceId("strata-gpu0");
    private final ByteArrayOutputStream received = new ByteArrayOutputStream();
    private final List<String> opened = new ArrayList<>();

    DownloadContainerFilePortImplementorComponentTest() {
        repository.save(new LlmService(strata, new LlmServiceName("Strata GPU0"), new LlmServiceTypeId("strata"), Map.of(),
                new DeviceAssignment(Set.of())));
    }

    @Test
    void streamsTheFileWithItsNameAndSizeIntoTheSink() {
        ManagedContainer container = runtime.create(strata, List.of(), "f1", new ContainerSpec.Builder("strata:1", 8000).build(), Optional.empty());
        files.putFile(container.containerId(), LOG, "model loaded\n".getBytes(StandardCharsets.UTF_8));

        download.download(strata, LOG, this::sink);

        assertThat(opened).containsExactly("server.log 13");
        assertThat(received.toString(StandardCharsets.UTF_8)).isEqualTo("model loaded\n");
    }

    @Test
    void reportsAMissingFileOrContainer() {
        assertThatThrownBy(() -> download.download(strata, LOG, this::sink)).isInstanceOf(ContainerFileNotFoundException.class);

        runtime.create(strata, List.of(), "f1", new ContainerSpec.Builder("strata:1", 8000).build(), Optional.empty());

        assertThatThrownBy(() -> download.download(strata, LOG, this::sink)).isInstanceOf(ContainerFileNotFoundException.class);
        assertThat(opened).isEmpty();
    }

    @Test
    void refusesWhenSwitchedOffOrTheServiceIsUnknown() {
        assertThatThrownBy(() -> download.download(new LlmServiceId("gone"), LOG, this::sink))
                .isInstanceOf(LlmServiceNotFoundException.class);

        settings.save(new ContainerFilesSettings(false, ContainerFilesSettings.DEFAULTS.budget(), 256 * 1024, 1000));

        assertThatThrownBy(() -> download.download(strata, LOG, this::sink)).isInstanceOf(ContainerFilesDisabledException.class);
    }

    private ByteArrayOutputStream sink(String fileName, long size) {
        opened.add(fileName + " " + size);
        return received;
    }
}
