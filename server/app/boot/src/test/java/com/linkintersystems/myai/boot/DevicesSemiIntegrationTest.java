package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class DevicesSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void listsTheDevicesFoundUnderTheConfiguredRoots() throws IOException {
        Path gpu = Files.createDirectories(root.resolve("sys/bus/pci/devices/0000:7a:00.0/drm/renderD128"))
                .getParent().getParent();
        Files.writeString(gpu.resolve("class"), "0x038000");
        Files.writeString(gpu.resolve("vendor"), "0x1002");
        Files.writeString(gpu.resolve("device"), "0x13c0");
        Files.createDirectories(root.resolve("proc"));

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(MyaiApplication.class)
                .properties("server.port=0", "myai.plugins.directory=" + root.resolve("plugins"),
                        "myai.devices.sys-root=" + root.resolve("sys"), "myai.devices.proc-root=" + root.resolve("proc"))
                .run()) {
            assertThat(context.getBean(ListLlmDevicesPort.class).devices()).extracting(LlmDevice::kind)
                    .containsExactly(LlmDeviceKind.INTEGRATED_GPU, LlmDeviceKind.CPU);
        }
    }
}
