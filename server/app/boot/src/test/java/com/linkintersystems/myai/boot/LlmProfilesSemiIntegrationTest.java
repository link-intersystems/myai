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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LlmProfilesSemiIntegrationTest {

    private static final String NAV_ENTRY = "href=\"/profiles\">LLM profiles</a>";
    private static final String NO_ACTIVE_PROFILE_SELECTED = "value=\"\" selected=\"selected\">No active profile</option>";
    private static final String NOTICE = "<strong>Cloud</strong> is no longer the active LLM profile.";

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
        String coding;
        String cloud;
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai ada = admin.anotherBrowser()) {
            local = service(admin, "ollama-rocm", "Local");
            remote = service(admin, "openai-compatible", "Remote");
            String strategy = id(admin.routingStrategy("passthrough", "Direct"));
            admin.post("/profiles", form("Coding", local, ""));
            admin.post("/profiles", form("Cloud", remote, strategy));
            String profiles = admin.get("/profiles").body();
            coding = profileId(profiles, "Coding");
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

            ada.post("/profiles/switch", Map.of("profile", List.of(coding)));
            finishedBanner(ada);
            assertThat(isRunning(local)).isTrue();
            crash(local);
        }

        try (RunningMyai admin = new RunningMyai(root, containers, List.of("myai.safe-start=true"))) {
            assertThat(admin.get("/").body()).contains("value=\"" + coding + "\" selected=\"selected\"");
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

    @Test
    void theBackupRoundTripKeepsTheProfilesClearsTheActiveOneAndStartsOrStopsNothing() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers)) {
            String local = service(admin, "ollama-rocm", "Local");
            String spare = service(admin, "ollama-rocm", "Spare");
            String strategy = id(admin.routingStrategy("passthrough", "Direct"));
            admin.post("/profiles", form("Coding", local, strategy));
            String coding = profileId(admin.get("/profiles").body(), "Coding");
            admin.post("/profiles/switch", Map.of("profile", List.of(coding)));
            finishedBanner(admin);
            String exported = admin.post("/tools/backup/export", Map.of()).body();
            assertThat(admin.get("/profiles").body()).contains("value=\"" + coding + "\" selected=\"selected\"");

            admin.upload("/tools/backup/import", "file", "backup.json", exported);

            String page = admin.get("/profiles").body();
            assertThat(page).contains("Coding", "Local", "Direct", NO_ACTIVE_PROFILE_SELECTED).doesNotContain("<strong>active</strong>",
                    "value=\"" + coding + "\" selected=\"selected\"");
            assertThat(isRunning(local)).isTrue();
            assertThat(isRunning(spare)).isFalse();
        }
    }

    @Test
    void whileAUserSwitchesOthersSeeItAndCanChangeNothing() throws Exception {
        BlockingStarts blocking = new BlockingStarts();
        try (RunningMyai admin = new RunningMyai(root, blocking); RunningMyai ada = admin.anotherBrowser()) {
            String local = service(admin, "ollama-rocm", "Local");
            String other = service(admin, "ollama-rocm", "Other");
            String strategy = admin.routingStrategy("passthrough", "Direct");
            admin.post("/profiles", form("Coding", local, ""));
            String coding = profileId(admin.get("/profiles").body(), "Coding");
            logInAsUser(admin, ada);
            blocking.blockStarts();
            try {
                admin.post("/profiles/switch", Map.of("profile", List.of(coding)));
                blocking.awaitBlockedStart();

                assertThat(ada.get("/services").body()).contains("Another user is switching to the LLM profile",
                        "<strong>Coding</strong>", "data-switch-profile data-switch-control disabled=\"disabled\"");
                assertInProgress(ada.post("/services/" + other + "/start", Map.of()));
                assertInProgress(ada.post("/profiles/switch", Map.of("profile", List.of(""))));
                assertInProgress(ada.post(strategy + "/activate", Map.of()));

                assertThat(blocking.containerOf(new LlmServiceId(other))).isEmpty();
                assertThat(ada.get("/routing").body()).doesNotContain("title=\"Active: deactivate\"");
                assertThat(ada.get("/profiles").body()).contains("value=\"" + coding + "\" selected=\"selected\"");
            } finally {
                blocking.release();
            }
            finishedBanner(admin);
            assertThat(blocking.containerOf(new LlmServiceId(local))).hasValueSatisfying(container ->
                    assertThat(container.isRunning()).isTrue());
        }
    }

    @Test
    void activatingARoutingStrategyOrDeactivatingAnExternalServiceByHandEndsTheActiveProfile() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers)) {
            String remote = service(admin, "openai-compatible", "Remote");
            String strategy = admin.routingStrategy("passthrough", "Direct");
            admin.post("/profiles", form("Cloud", remote, ""));
            String cloud = profileId(admin.get("/profiles").body(), "Cloud");

            switchAndFinish(admin, cloud);
            admin.post(strategy + "/activate", Map.of());
            assertEndedOn(admin.get("/routing").body(), cloud);

            switchAndFinish(admin, cloud);
            admin.post("/services/" + remote + "/deactivate", Map.of("from", List.of("services")));
            assertEndedOn(admin.get("/services").body(), cloud);
        }
    }

    @Test
    void aProfileRowWarnsAboutAStrategyThatNeedsServicesOutsideTheProfile() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers)) {
            String remote = service(admin, "openai-compatible", "Remote");
            String strategy = admin.routingStrategy("passthrough", "Direct");
            admin.post(strategy, Map.of("strategy-name", List.of("Direct"), "service", List.of(remote), "model", List.of("")));
            admin.post("/profiles", form("Router only", "", id(strategy)));
            admin.post("/profiles", form("Complete", remote, id(strategy)));

            String page = admin.get("/profiles").body();

            assertThat(page).containsOnlyOnce("<span class=\"warning\" title=\"Direct sends requests to Remote, which is not in this profile\">⚠</span>");
            assertThat(page.substring(page.indexOf(">Router only<"))).contains("⚠");
            assertThat(page.substring(page.indexOf(">Complete<"), page.indexOf(">Router only<"))).doesNotContain("⚠");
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

    private void switchAndFinish(RunningMyai myai, String profile) throws Exception {
        myai.post("/profiles/switch", Map.of("profile", List.of(profile)));
        finishedBanner(myai);
        assertThat(myai.get("/profiles").body()).contains("value=\"" + profile + "\" selected=\"selected\"");
    }

    private void assertEndedOn(String page, String profile) {
        assertThat(page).contains(NOTICE, NO_ACTIVE_PROFILE_SELECTED).doesNotContain("value=\"" + profile + "\" selected=\"selected\"");
    }

    private void assertInProgress(HttpResponse<String> rejected) {
        assertThat(rejected.statusCode()).isNotEqualTo(500);
        assertThat(rejected.body()).contains("A switch to the LLM profile Coding is in progress");
    }

    private void crash(String service) {
        containers.stop(containers.containerOf(new LlmServiceId(service)).orElseThrow());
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

    private static final class BlockingStarts extends ContainerRuntimePortMock {

        private final CountDownLatch blockedStart = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);
        private volatile boolean blocking;

        @Override
        public void start(ManagedContainer container) {
            if (blocking) {
                blockedStart.countDown();
                await(released);
            }
            super.start(container);
        }

        void blockStarts() {
            blocking = true;
        }

        void awaitBlockedStart() {
            await(blockedStart);
        }

        void release() {
            blocking = false;
            released.countDown();
        }

        private void await(CountDownLatch latch) {
            try {
                if (!latch.await(30, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("The latch was not counted down");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }
}
