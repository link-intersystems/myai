package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.port.out.container.ContainerFilesPortMock;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContainerFilesSemiIntegrationTest {

    private static final Instant MODIFIED = Instant.parse("2026-11-14T09:41:00Z");

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();

    @BeforeEach
    void bundleTheGreetingPlugin() throws IOException {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void anAdminBrowsesADirectoryAndPreviewsAFileOfAServicesContainer() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = startedService(myai);
            ContainerFilesPortMock files = myai.bean(ContainerFilesPortMock.class);
            String container = containers.containers().getFirst().containerId();
            ContainerPath logs = new ContainerPath("/workspace/logs");
            files.putDirectory(container, logs, new DirectoryListing(List.of(
                    new ContainerFileEntry("server.log", ContainerFileKind.FILE, 13, MODIFIED, Optional.empty()),
                    new ContainerFileEntry("old", ContainerFileKind.DIRECTORY, 0, MODIFIED, Optional.empty())), true));
            files.putFile(container, logs.resolve("server.log"), "model loaded\n".getBytes(StandardCharsets.UTF_8));

            assertThat(myai.get(service).body()).contains("href=\"" + service + "/files\"");
            HttpResponse<String> page = myai.get(service + "/files?path=/workspace/logs&file=server.log");

            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.body()).contains("Container files").contains("old/").contains("server.log")
                    .contains("model loaded").contains("href=\"" + service + "/files?path=/workspace\"")
                    .contains("href=\"" + service + "/files/download?path=/workspace/logs/server.log\"");

            HttpResponse<String> download = myai.get(service + "/files/download?path=/workspace/logs/server.log");
            assertThat(download.statusCode()).isEqualTo(200);
            assertThat(download.headers().firstValue("Content-Disposition")).contains("attachment; filename=\"server.log\"");
            assertThat(download.headers().firstValue("Content-Length")).contains("13");
            assertThat(download.body()).isEqualTo("model loaded\n");
            assertThat(myai.get(service + "/files/download?path=/workspace/logs/gone.log").statusCode()).isEqualTo(404);
        }
    }

    @Test
    void saysThatAnIncompleteListingIsCompleteWhileTheServiceRunsOnlyWhenItIsStopped() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = startedService(myai);
            String container = containers.containers().getFirst().containerId();
            myai.bean(ContainerFilesPortMock.class).putDirectory(container, new ContainerPath("/models"), new DirectoryListing(List.of(
                    new ContainerFileEntry("blobs", ContainerFileKind.DIRECTORY, 0, MODIFIED, Optional.empty())), false));

            assertThat(myai.get(service + "/files?path=/models").body()).contains("Listing incomplete")
                    .doesNotContain("It is listed completely while the service runs.");

            myai.post(service + "/stop", Map.of());

            assertThat(myai.get(service + "/files?path=/models").body()).contains("Listing incomplete")
                    .contains("It is listed completely while the service runs.");
        }
    }

    @Test
    void onlyAdminsBrowseAndAnAdminCanSwitchItOffAndSetTheLimits() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai visitor = admin.anotherBrowser()) {
            String service = startedService(admin);
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            visitor.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            visitor.logIn("ada", "lovelace1");

            assertThat(visitor.get(service + "/files").statusCode()).isEqualTo(403);
            assertThat(visitor.get(service + "/files/download?path=/etc/hostname").statusCode()).isEqualTo(403);
            assertThat(visitor.get(service).body()).doesNotContain(service + "/files");
            assertThat(admin.get("/users?tab=settings").body()).contains("Allow browsing container files");

            assertThat(admin.post("/users/container-files", Map.of("budgetSeconds", List.of("30"), "budgetMegabytes",
                    List.of("2048"), "previewKilobytes", List.of("512"), "maxEntries", List.of("5000"))).statusCode()).isEqualTo(302);

            assertThat(admin.get("/users?tab=settings").body()).contains("value=\"30\"").contains("value=\"2048\"").contains("value=\"512\"")
                    .contains("value=\"5000\"");
            assertThat(admin.get(service + "/files").statusCode()).isEqualTo(404);
            assertThat(admin.get(service + "/files/download?path=/etc/hostname").statusCode()).isEqualTo(404);
            assertThat(admin.get(service).body()).doesNotContain(service + "/files");
        }
    }

    private String startedService(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of("Hello")));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        myai.post(service, Map.of("service-name", List.of("Hello"), "service-devices", List.of("cpu"), "greeting", List.of("Hi")));
        myai.post(service + "/start", Map.of());
        return service;
    }
}
