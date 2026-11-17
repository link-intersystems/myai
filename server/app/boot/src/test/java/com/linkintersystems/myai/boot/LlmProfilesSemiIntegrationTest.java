package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LlmProfilesSemiIntegrationTest {

    private static final String NAV_ENTRY = "href=\"/profiles\">LLM profiles</a>";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();

    @BeforeEach
    void bundleThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void anAdminCreatesEditsAndRemovesProfilesThatSurviveARestart() throws Exception {
        String remote;
        try (RunningMyai admin = new RunningMyai(root, containers)) {
            remote = service(admin, "openai-compatible", "Remote");
            String strategy = admin.routingStrategy("passthrough", "Direct");

            assertThat(admin.get("/profiles?edit=new").body()).contains("none (router rejects every request)", "Remote", "external");
            assertThat(admin.post("/profiles", form("Cloud", remote, id(strategy))).statusCode()).isEqualTo(302);
            assertThat(admin.post("/profiles", form("Everything off", "", "")).statusCode()).isEqualTo(302);
            assertThat(admin.post("/profiles", form("cloud", "", "")).body()).contains("Another LLM profile is already named cloud");
            assertThat(admin.get("/profiles").body()).contains("Cloud", "Remote", "Direct", "Everything off", NAV_ENTRY);
            assertThat(admin.get("/profiles/warnings?service=" + remote).body()).isEqualTo("[]");
        }

        try (RunningMyai admin = new RunningMyai(root, containers)) {
            String page = admin.get("/profiles").body();
            assertThat(page).contains("Cloud", "Remote", "Direct", "Everything off");
            String cloud = profileId(page, "Cloud");
            assertThat(admin.get("/profiles?edit=" + cloud).body()).contains("value=\"Cloud\"", "checked=\"checked\"", "Cancel");

            assertThat(admin.post("/profiles/" + cloud, form("Cloud only", remote, "")).statusCode()).isEqualTo(302);
            assertThat(admin.get("/profiles").body()).contains("Cloud only").doesNotContain("Direct");
            admin.post("/services/" + remote + "/delete", Map.of());
            assertThat(admin.get("/profiles").body()).doesNotContain("Remote");
            assertThat(admin.post("/profiles/" + cloud + "/delete", Map.of()).statusCode()).isEqualTo(302);
            assertThat(admin.get("/profiles").body()).doesNotContain("Cloud only").contains("Everything off");
        }
    }

    @Test
    void usersSeeTheProfilesReadOnlyAndNothingWhenTheFeatureIsOff() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai ada = admin.anotherBrowser()) {
            admin.post("/profiles", form("Coding", "", ""));
            String coding = profileId(admin.get("/profiles").body(), "Coding");
            logInAsUser(admin, ada);

            String page = ada.get("/profiles?edit=" + coding).body();
            assertThat(page).contains("Coding", NAV_ENTRY).doesNotContain("Add an LLM profile", "name=\"edit\"", "/delete",
                    "Use LLM profiles", "profile-form\"");
            assertThat(ada.post("/profiles", form("Mine", "", "")).statusCode()).isEqualTo(403);
            assertThat(ada.post("/profiles/" + coding, form("Mine", "", "")).statusCode()).isEqualTo(403);
            assertThat(ada.post("/profiles/" + coding + "/delete", Map.of()).statusCode()).isEqualTo(403);
            assertThat(ada.post("/profiles/feature", Map.of()).statusCode()).isEqualTo(403);
            assertThat(ada.get("/profiles/warnings").statusCode()).isEqualTo(403);

            assertThat(admin.post("/profiles/feature", Map.of()).statusCode()).isEqualTo(302);

            assertThat(ada.get("/").body()).doesNotContain(NAV_ENTRY);
            assertThat(ada.get("/profiles").body()).contains("LLM profiles are switched off").doesNotContain("Coding");
            assertThat(admin.get("/").body()).contains(NAV_ENTRY);
            assertThat(admin.get("/profiles").body()).contains("Use LLM profiles").doesNotContain("Coding", "Add an LLM profile");
            admin.post("/profiles/feature", Map.of("enabled", List.of("true")));
            assertThat(ada.get("/profiles").body()).contains("Coding");
        }
    }

    @Test
    void aUserSwitchesBetweenProfilesAndTheActiveOneSurvivesARestartWithoutBeingApplied() throws Exception {
        String local;
        String remote;
        String cloud;
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai ada = admin.anotherBrowser()) {
            local = service(admin, "ollama-rocm", "Local");
            remote = service(admin, "openai-compatible", "Remote");
            String strategy = id(admin.routingStrategy("passthrough", "Direct"));
            admin.post("/profiles", form("Coding", local, ""));
            admin.post("/profiles", form("Cloud", remote, strategy));
            String profiles = admin.get("/profiles").body();
            String coding = profileId(profiles, "Coding");
            cloud = profileId(profiles, "Cloud");
            logInAsUser(admin, ada);

            HttpResponse<String> switched = ada.post("/profiles/switch", Map.of("profile", List.of(coding)),
                    "Referer", ada.baseUrl() + "/services");
            assertThat(switched.statusCode()).isEqualTo(302);
            assertThat(switched.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).endsWith("/services"));
            assertThat(finishedBanner(ada)).contains("Switched to <strong>Coding</strong>", "Deactivate Remote", "Start Local",
                    "Deactivate the router", "Dismiss");
            assertThat(admin.get("/profiles/switch").body()).doesNotContain("Coding");
            assertThat(isRunning(local)).isTrue();
            assertThat(ada.get("/profiles").body()).contains("<strong>active</strong>", "value=\"" + coding + "\" selected=\"selected\"");

            ada.post("/profiles/switch", Map.of("profile", List.of(cloud)));
            assertThat(finishedBanner(ada)).contains("Switched to <strong>Cloud</strong>", "Stop Local", "Activate Remote",
                    "Activate the routing strategy Direct");
            assertThat(isRunning(local)).isFalse();
            assertThat(ada.post("/profiles/" + cloud, form("Mine", "", "")).statusCode()).isEqualTo(403);

            ada.post("/profiles/switch/dismiss", Map.of());
            assertThat(ada.get("/profiles/switch").body()).doesNotContain("Cloud");
        }

        try (RunningMyai admin = new RunningMyai(root, containers)) {
            assertThat(admin.get("/").body()).contains("value=\"" + cloud + "\" selected=\"selected\"");
            assertThat(admin.get("/profiles/switch").body()).doesNotContain("Switch");
            assertThat(isRunning(local)).isFalse();
        }
    }

    @Test
    void aManualStopEndsTheActiveProfileAndThePageSaysSo() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers)) {
            String local = service(admin, "ollama-rocm", "Local");
            admin.post("/profiles", form("Coding", local, ""));
            String coding = profileId(admin.get("/profiles").body(), "Coding");
            admin.post("/profiles/switch", Map.of("profile", List.of(coding)));
            finishedBanner(admin);
            assertThat(isRunning(local)).isTrue();

            HttpResponse<String> stopped = admin.post("/services/" + local + "/stop", Map.of("from", List.of("services")));

            assertThat(stopped.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).endsWith("/services"));
            String page = admin.get("/services").body();
            assertThat(page).contains("<strong>Coding</strong> is no longer the active LLM profile.");
            assertThat(page).doesNotContain("value=\"" + coding + "\" selected=\"selected\"");
            assertThat(isRunning(local)).isFalse();
            assertThat(admin.get("/services").body()).doesNotContain("is no longer the active LLM profile");
        }
    }

    private String finishedBanner(RunningMyai myai) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            String banner = myai.get("/profiles/switch").body();
            if (!banner.contains("data-running=\"true\"")) {
                return banner;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("The switch did not finish");
    }

    private boolean isRunning(String service) {
        return containers.containerOf(new LlmServiceId(service)).filter(ManagedContainer::isRunning).isPresent();
    }

    private Map<String, List<String>> form(String name, String service, String strategy) {
        return Map.of("name", List.of(name), "service", service.isEmpty() ? List.of() : List.of(service),
                "strategy", List.of(strategy));
    }

    private String profileId(String page, String name) {
        int row = page.indexOf(">" + name + "<", page.indexOf("<tbody>"));
        int edit = page.indexOf("name=\"edit\" value=\"", row) + "name=\"edit\" value=\"".length();
        return page.substring(edit, page.indexOf('"', edit));
    }

    private String id(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private String service(RunningMyai myai, String type, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of(type), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        return id(location);
    }

    private void logInAsUser(RunningMyai admin, RunningMyai ada) throws Exception {
        admin.post("/users/registration", Map.of("mode", List.of("MANUAL_APPROVAL")));
        ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
        admin.post("/users/ada/approve", Map.of());
        assertThat(ada.logIn("ada", "lovelace1").statusCode()).isEqualTo(302);
    }
}
