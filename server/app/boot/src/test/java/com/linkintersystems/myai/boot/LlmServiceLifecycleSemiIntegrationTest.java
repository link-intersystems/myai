package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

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

class LlmServiceLifecycleSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();

    @BeforeEach
    void bundleTheGreetingPlugin() throws IOException {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void startsAndStopsAServiceAndShowsWhenItNeedsARestart() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = add(myai, "Hello", "Hello");

            assertThat(myai.post(service + "/start", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).contains("class=\"badge online\"").contains("Stop").doesNotContain("restart required");
            assertThat(myai.get("/services").body()).contains("class=\"badge online\"");

            save(myai, service, "Hello", "Moin");
            assertThat(myai.get(service).body()).contains("restart required");

            assertThat(myai.post(service + "/restart", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).doesNotContain("restart required");

            assertThat(myai.post(service + "/stop", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).contains("class=\"badge offline\"").contains("Start");
        }
    }

    @Test
    void asksWhatToDoWhenARunningServiceSharesADevice() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String first = add(myai, "First", "Hello");
            String second = add(myai, "Second", "Hello");
            myai.post(first + "/start", Map.of());

            HttpResponse<String> conflict = myai.post(second + "/start", Map.of());

            assertThat(conflict.statusCode()).isEqualTo(200);
            assertThat(conflict.body()).contains("Device conflict").contains("First").contains("(CPU: ")
                    .contains("STOP_CONFLICTING").contains("START_ANYWAY");
            assertThat(myai.post(second + "/start", Map.of("resolution", List.of("STOP_CONFLICTING"))).statusCode())
                    .isEqualTo(302);
            assertThat(myai.get(first).body()).contains("class=\"badge offline\"");
            assertThat(myai.get(second).body()).contains("class=\"badge online\"");
        }
    }

    @Test
    void stopsTheRunningServicesWithMyaiAndStartsThemAgainWhenMyaiStarts() throws Exception {
        String running;
        String stopped;
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            running = add(myai, "Running", "Hello");
            stopped = add(myai, "Stopped", "Hello");
            myai.post(running + "/start", Map.of());
        }
        assertThat(containers.containers()).noneMatch(ManagedContainer::isRunning);

        try (RunningMyai myai = new RunningMyai(root, containers)) {
            assertThat(myai.get(running).body()).contains("class=\"badge online\"");
            assertThat(myai.get(stopped).body()).contains("class=\"badge offline\"");
        }
    }

    @Test
    void safeStartDoesNotStartTheServicesThatRanBefore() throws Exception {
        String service;
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            service = add(myai, "Hello", "Hello");
            myai.post(service + "/start", Map.of());
        }

        try (RunningMyai myai = new RunningMyai(root, containers, List.of("myai.safe-start=true"))) {
            assertThat(myai.get(service).body()).contains("class=\"badge offline\"");
        }
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            assertThat(myai.get(service).body()).contains("class=\"badge online\"");
        }
    }

    @Test
    void leavesTheServicesAloneWhenAnAdminUnbindsThemFromMyai() throws Exception {
        String service;
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            assertThat(myai.get("/users?tab=settings").body()).contains("Run the services with myai");
            assertThat(myai.post("/users/service-binding", Map.of()).statusCode()).isEqualTo(302);
            service = add(myai, "Hello", "Hello");
            myai.post(service + "/start", Map.of());
        }

        assertThat(containers.containers()).singleElement().satisfies(container -> assertThat(container.isRunning()).isTrue());
    }

    @Test
    void streamsTheContainerLogAsServerSentEvents() throws Exception {
        containers.putLog("model loaded");
        try (RunningMyai myai = new RunningMyai(root, containers)) {
            String service = add(myai, "Hello", "Hello");
            myai.post(service + "/start", Map.of());

            HttpResponse<String> logs = myai.get(service + "/logs");

            assertThat(logs.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/event-stream"));
            assertThat(logs.body()).contains("data:model loaded");
        }
    }

    private String add(RunningMyai myai, String name, String greeting) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        String service = location.substring(location.indexOf("/services/"));
        save(myai, service, name, greeting);
        return service;
    }

    private void save(RunningMyai myai, String service, String name, String greeting) throws Exception {
        assertThat(myai.post(service, Map.of("service-name", List.of(name), "service-devices", List.of("cpu"),
                "greeting", List.of(greeting))).statusCode()).isEqualTo(302);
    }
}
