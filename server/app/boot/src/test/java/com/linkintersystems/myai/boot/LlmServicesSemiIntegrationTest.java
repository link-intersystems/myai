package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LlmServicesSemiIntegrationTest {

    @TempDir
    private Path root;

    @BeforeEach
    void bundleTheGreetingPlugin() throws IOException {
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void addsAServiceOfAPluginTypeAndEditsItsPluginSettingsAndDevices() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String service = add(myai, "Hello service");

            String editor = myai.get(service).body();
            assertThat(editor).contains("name=\"greeting\" value=\"Hello\"").contains("0 devices assigned").contains("cpu");

            HttpResponse<String> saved = myai.post(service, Map.of("service-name", List.of("Hello service"),
                    "service-devices", List.of("cpu"), "greeting", List.of("Moin"), "token", List.of("s3cret")));
            assertThat(saved.statusCode()).isEqualTo(302);
            assertThat(myai.get(service).body()).contains("value=\"Moin\"").contains("1 devices assigned")
                    .contains("token is set").doesNotContain("s3cret");
        }
        assertThat(Files.readString(root.resolve("data/secrets/llm-service-secrets.json"))).contains("s3cret");
        assertThat(Files.readString(root.resolve("data/llm-services.json"))).contains("Moin").doesNotContain("s3cret");
    }

    @Test
    void showsThePluginsPageAgainWhenItRejectsTheSettings() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String service = add(myai, "Hello service");

            HttpResponse<String> rejected = myai.post(service, Map.of("service-name", List.of("Hello service"),
                    "greeting", List.of(" ")));

            assertThat(rejected.statusCode()).isEqualTo(200);
            assertThat(rejected.body()).contains("A greeting is required");
            assertThat(myai.get(service).body()).contains("value=\"Hello\"");
        }
    }

    @Test
    void blocksCrossSiteRequests() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            HttpResponse<String> response = myai.post("/services", Map.of("type", List.of("greeting"),
                    "name", List.of("Evil")), "Sec-Fetch-Site", "cross-site");

            assertThat(response.statusCode()).isEqualTo(403);
            assertThat(myai.get("/services").body()).doesNotContain("Evil");
        }
    }

    @Test
    void keepsServicesOfADeletedPluginAsUnknownTypeThatCanOnlyBeRemoved() throws Exception {
        String service;
        try (RunningMyai myai = new RunningMyai(root)) {
            service = add(myai, "Hello service");
        }
        Files.delete(root.resolve("plugins/greeting-1.0.jar"));

        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(myai.get("/services").body()).contains("Hello service").contains("unknown type greeting");
            assertThat(myai.get(service).statusCode()).isEqualTo(409);

            assertThat(myai.post(service + "/delete", Map.of()).statusCode()).isEqualTo(302);
            assertThat(myai.get("/services").body()).doesNotContain("Hello service");
        }
    }

    private String add(RunningMyai myai, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of(name)));
        assertThat(created.statusCode()).isEqualTo(302);
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
