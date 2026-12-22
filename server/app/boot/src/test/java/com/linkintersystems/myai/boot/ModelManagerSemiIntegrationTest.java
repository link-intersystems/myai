package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelManagerSemiIntegrationTest {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final Pattern CANCEL = Pattern.compile("action=\"([^\"]+/cancel)\"");

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final Map<String, Boolean> storage = new ConcurrentHashMap<>();
    private final CountDownLatch pulling = new CountDownLatch(1);

    @BeforeEach
    void bundleTheGreetingPluginAndAnswerModelCommands() throws IOException {
        new TestPluginJar("1.16").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
        storage.put("hello", true);
        containers.answerCommands(this::answer);
    }

    @Test
    void listsTheModelsOfAStoppedServiceAndInstallsOneWithProgress() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = createdService(myai);

            assertThat(myai.get(service).body()).contains("<details class=\"model-manager-panel collapsible\" id=\"models\"")
                    .contains("<summary><h3>Models</h3></summary>").contains("model-manager.js");
            myai.get(service + "/models?open=true");
            String listed = awaitSection(myai, service, body -> body.contains("data-pick=\"hello\"") && !body.contains("data-live"));
            assertThat(listed).contains("400 KB free of 1000 KB").contains("selected")
                    .contains("selected; choose another model first").contains("value=\"goodbye\"")
                    .contains("label=\"✓ installed\"").contains("models are installed and removed in a separate task container");

            String queued = myai.post(service + "/models/install", Map.of("name", List.of("goodbye"))).body();
            assertThat(queued).contains("goodbye").contains("data-live");
            String running = awaitSection(myai, service, body -> body.contains("running in a task container") && body.contains("pulling"));
            assertThat(running).contains("by admin").contains("width:50.0%");
            pulling.countDown();

            String installed = awaitSection(myai, service, body -> body.contains("data-pick=\"goodbye\"") && !body.contains("data-live"));
            assertThat(installed).doesNotContain("Cancel");
            assertThat(myai.post(service + "/models/install", Map.of("name", List.of("goodbye"))).body())
                    .contains("Already installed.");
        }
    }

    @Test
    void cancelsARunningInstall() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = createdService(myai);
            myai.post(service + "/models/install", Map.of("name", List.of("goodbye")));
            String running = awaitSection(myai, service, body -> body.contains("pulling"));
            Matcher cancel = CANCEL.matcher(running);
            assertThat(cancel.find()).isTrue();

            myai.post(cancel.group(1), Map.of());

            String cancelled = awaitSection(myai, service, body -> !body.contains("data-live"));
            assertThat(cancelled).doesNotContain("Cancel").contains("incomplete");
        }
    }

    @Test
    void onlyAnAdminSwitchesTheModelManagerOff() throws Exception {
        try (RunningMyai admin = new RunningMyai(root, containers); RunningMyai ada = admin.anotherBrowser()) {
            String service = createdService(admin);
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");

            String id = service.substring("/services/".length());
            assertThat(admin.get("/users?tab=settings").body()).contains("id=\"model-manager\"").contains("name=\"modelManager\"").contains("value=\"" + id + "\" checked");
            assertThat(ada.post("/users/model-manager", Map.of()).statusCode()).isEqualTo(403);

            admin.post("/users/model-manager", Map.of());

            assertThat(admin.get("/users?tab=settings").body()).contains("value=\"" + id + "\"").doesNotContain("value=\"" + id + "\" checked");
            assertThat(admin.get(service + "/models").body()).contains("The model manager is off for this service")
                    .contains("/users?tab=settings#model-manager").doesNotContain("Install a model");
            assertThat(ada.get(service + "/models").body()).doesNotContain("/users?tab=settings#model-manager");
            assertThat(ada.post(service + "/models/install", Map.of("name", List.of("goodbye"))).statusCode()).isEqualTo(409);
            admin.post("/users/model-manager", Map.of("on", List.of(id)));
            assertThat(admin.get(service + "/models").body()).contains("Install a model");
        }
    }

    private TaskResult answer(LlmServiceId service, ContainerRuntimePortMock.Site site, List<String> command, Predicate<String> lines) {
        if (command.getFirst().equals("sh")) {
            lines.test("/dev/nvme0n1p2 1000 600 400 60% /models");
            lines.test("100\t/models");
            return new TaskResult(0, false);
        }
        return switch (command.get(1)) {
            case "list" -> {
                storage.forEach((model, complete) -> lines.test(model + " 4096 " + complete));
                yield new TaskResult(0, false);
            }
            case "install" -> installed(command.get(2), lines);
            default -> {
                storage.remove(command.get(2));
                yield new TaskResult(0, false);
            }
        };
    }

    private TaskResult installed(String model, Predicate<String> lines) {
        storage.put(model, false);
        while (pulling.getCount() > 0) {
            if (!lines.test("progress 0.5")) {
                return new TaskResult(143, true);
            }
            pause();
        }
        storage.put(model, true);
        return new TaskResult(0, false);
    }

    private String createdService(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of("Hello")));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }

    private String awaitSection(RunningMyai myai, String service, Predicate<String> condition) throws Exception {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        String body = myai.get(service + "/models").body();
        while (!condition.test(body)) {
            assertThat(System.nanoTime()).as("waited for the model manager section, last saw %s", body).isLessThan(deadline);
            pause();
            body = myai.get(service + "/models").body();
        }
        return body;
    }

    private void pause() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
