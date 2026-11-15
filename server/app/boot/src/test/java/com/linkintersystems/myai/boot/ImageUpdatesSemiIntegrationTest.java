package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPortMock;
import com.linkintersystems.myai.port.out.registry.RegistryLoginRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryRateLimitedException;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageUpdatesSemiIntegrationTest {

    private static final ImageRepository OLLAMA = new ImageRepository("docker.io", "ollama/ollama");

    @TempDir
    private Path root;

    @BeforeEach
    void bundleTheBuiltPlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void storesTheTagsOfTheServiceImageAndForgetsThemWhenTheServiceIsRemoved() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            ImageRegistryPortMock registry = myai.bean(ImageRegistryPortMock.class);
            registry.putTags(OLLAMA, List.of(new RegistryTag("0.41.0-rocm", Optional.empty())));
            String service = add(myai, "ollama-rocm", "GPU");
            add(myai, "ollama-vulkan", "Vulkan");

            myai.bean(ImageUpdateCheckPort.class).checkDue();

            Path checks = root.resolve("data/image-update-checks.json");
            assertThat(registry.tagRequests(OLLAMA)).isEqualTo(1);
            assertThat(Files.readString(checks)).contains("0.41.0-rocm").contains("ollama/ollama");

            myai.post(service + "/delete", Map.of());

            assertThat(Files.readString(checks)).contains("0.41.0-rocm");
            assertThat(Files.readString(checks)).doesNotContain(service.substring("/services/".length()));
        }
    }

    @Test
    void linksARejectedRegistryCredentialToTheSecretsPage() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            myai.bean(ImageRegistryPortMock.class).fail(OLLAMA, new RegistryLoginRejectedException(new RegistryHost("docker.io")));
            add(myai, "ollama-rocm", "GPU");

            myai.bean(ImageUpdateCheckPort.class).checkDue();

            assertThat(myai.get("/services").body()).contains("The registry docker.io rejected the registry credential")
                    .contains("Check the registry credentials").contains("href=\"/secrets\"");
        }
    }

    @Test
    void marksAServiceWithANewerVersionOfItsVariantOnTheDashboardAndItsPage() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            myai.bean(ImageRegistryPortMock.class).putTags(OLLAMA,
                    List.of(new RegistryTag("0.40.16-rocm", Optional.empty()), new RegistryTag("0.41.0-rocm", Optional.empty())));
            String rocm = add(myai, "ollama-rocm", "GPU");
            String vulkan = add(myai, "ollama-vulkan", "Vulkan");
            assertThat(myai.get(rocm).body()).doesNotContain("badge updateable");

            myai.bean(ImageUpdateCheckPort.class).checkDue();

            assertThat(myai.get(rocm).body()).contains("badge updateable");
            assertThat(myai.get(vulkan).body()).as("no newer version without suffix").doesNotContain("badge updateable");
            assertThat(myai.get("/").body()).containsOnlyOnce("badge updateable");
        }
    }

    @Test
    void browsesTheImageVersionsOfAServiceAndSavesThePickedOne() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            ImageRepository searxng = new ImageRepository("docker.io", "searxng/searxng");
            myai.bean(ImageRegistryPortMock.class).putTags(searxng, List.of(new RegistryTag("latest", Optional.empty()),
                    new RegistryTag("2026.11.1-abc", Optional.of(Instant.parse("2026-11-01T00:00:00Z")))));
            myai.bean(ImageRegistryPortMock.class).putDigest(searxng, "2026.11.1-abc", new ImageDigest("sha256:pinned"));
            String service = add(myai, "searxng", "Search");
            assertThat(myai.get(service).body()).contains("Browse versions").contains("image-versions.js").contains("name=\"service-image\"")
                    .contains("data-image-field=\"image\"");

            HttpResponse<String> versions = myai.get(service + "/image-versions");
            assertThat(versions.statusCode()).isEqualTo(200);
            assertThat(versions.body()).contains("\"repository\":\"docker.io/searxng/searxng\"").contains("\"floating\":true")
                    .contains("\"image\":\"docker.io/searxng/searxng:2026.11.1-abc\"").contains("\"published\":\"2026-11-01T00:00:00Z\"");
            assertThat(myai.get(service + "/image-versions/digest?tag=2026.11.1-abc").body()).contains("sha256:pinned");

            HttpResponse<String> saved = myai.post(service, Map.of("service-name", List.of("Search"),
                    "image", List.of("docker.io/searxng/searxng:latest"), "service-image", List.of("docker.io/searxng/searxng:2026.11.1-abc")));

            assertThat(saved.statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).contains("value=\"docker.io/searxng/searxng:2026.11.1-abc\"");
        }
    }

    @Test
    void offersNoVersionsWhileTheCheckIsOff() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String service = add(myai, "searxng", "Search");
            myai.post("/image-updates", Map.of("intervalHours", List.of("24")));

            assertThat(myai.get(service).body()).doesNotContain("Browse versions");
            assertThat(myai.get(service + "/image-versions").statusCode()).isEqualTo(404);
        }
    }

    @Test
    void anAdminSwitchesTheCheckOffAndSetsItsInterval() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            ImageRegistryPortMock registry = myai.bean(ImageRegistryPortMock.class);
            add(myai, "ollama-rocm", "GPU");
            assertThat(myai.get("/services").body()).contains("Check the registries for newer image versions")
                    .contains("name=\"intervalHours\"").contains("value=\"24\"");

            HttpResponse<String> changed = myai.post("/image-updates", Map.of("intervalHours", List.of("6")));
            myai.bean(ImageUpdateCheckPort.class).checkDue();

            assertThat(changed.statusCode()).isEqualTo(302);
            assertThat(registry.tagRequests(OLLAMA)).isZero();
            assertThat(myai.get("/services").body()).contains("value=\"6\"");
        }
    }

    @Test
    void showsAFailedCheckToAdmins() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            myai.bean(ImageRegistryPortMock.class).fail(OLLAMA, new RegistryRateLimitedException("limited", Optional.empty()));
            add(myai, "ollama-rocm", "GPU");

            myai.bean(ImageUpdateCheckPort.class).checkDue();

            assertThat(myai.get("/services").body()).contains("GPU: The registry is rate-limiting requests");
        }
    }

    @Test
    void onlyAnAdminMayChangeTheCheck() throws Exception {
        try (RunningMyai myai = new RunningMyai(root); RunningMyai stranger = myai.anotherBrowser()) {
            HttpResponse<String> rejected = stranger.post("/image-updates", Map.of("intervalHours", List.of("6")));

            assertThat(rejected.statusCode()).isNotEqualTo(200);
            assertThat(myai.get("/services").body()).contains("value=\"24\"");
        }
    }

    private String add(RunningMyai myai, String type, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of(type), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
