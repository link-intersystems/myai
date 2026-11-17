package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExternalLlmServiceActivationSemiIntegrationTest {

    private static final String DEACTIVATED_BADGE = "class=\"badge external deactivated\"";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void aUserDeactivatesAnExternalServiceWhichStaysDeactivatedAfterARestartUntilActivated() throws Exception {
        String service;
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai ada = admin.anotherBrowser()) {
            service = add(admin);
            assertThat(admin.get("/services").body()).contains("/deactivate").doesNotContain(DEACTIVATED_BADGE);
            logInAsUser(admin, ada);

            assertThat(ada.post(service + "/deactivate", Map.of("from", List.of("services"))).headers().firstValue("Location"))
                    .hasValueSatisfying(location -> assertThat(location).endsWith("/services"));
        }

        try (RunningMyai myai = new RunningMyai(root, containers)) {
            assertThat(myai.get(service).body()).contains(DEACTIVATED_BADGE).contains("/activate");
            assertThat(myai.get("/").body()).contains(DEACTIVATED_BADGE);

            assertThat(myai.post(service + "/activate", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).doesNotContain(DEACTIVATED_BADGE).contains("/deactivate");
        }
    }

    @Test
    void managedServicesCannotBeDeactivated() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));

            assertThat(myai.post(service + "/deactivate", Map.of()).statusCode()).isEqualTo(409);
            assertThat(myai.get(service).body()).doesNotContain("/deactivate");
        }
    }

    private void logInAsUser(RunningMyai admin, RunningMyai ada) throws Exception {
        admin.post("/users/registration", Map.of("mode", List.of("MANUAL_APPROVAL")));
        ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
        admin.post("/users/ada/approve", Map.of());
        assertThat(ada.logIn("ada", "lovelace1").statusCode()).isEqualTo(302);
    }

    private String add(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("openai-compatible"), "name", List.of("Remote")));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
