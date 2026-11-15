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

class ToolsSemiIntegrationTest {

    @TempDir
    private Path root;

    @BeforeEach
    void thePlugins() throws IOException {
        for (String myai : List.of("source", "target")) {
            new BuiltPlugins().copyTo(root.resolve(myai).resolve("bundled"));
            Files.createDirectories(root.resolve(myai).resolve("proc"));
        }
    }

    @Test
    void exportsTheServicesAndRoutingStrategiesOfOneMyaiAndImportsThemIntoAnother() throws Exception {
        String exported;
        String withSecrets;
        try (RunningMyai source = new RunningMyai(root.resolve("source"))) {
            String id = service(source, "Search");
            source.post("/services/" + id, Map.of("service-name", List.of("Search"), "image", List.of("example/search:1"),
                    "secret-environment", List.of("TOKEN=t-1"), "port", List.of("8080")));
            source.routingStrategy("passthrough", "Direct");
            source.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            try (RunningMyai ada = source.anotherBrowser()) {
                ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            }

            HttpResponse<String> export = source.post("/tools/backup/export", Map.of());
            assertThat(export.headers().firstValue("Content-Disposition").orElseThrow()).contains("attachment").contains("myai-backup-");
            exported = export.body();
            withSecrets = source.post("/tools/backup/export", Map.of("secrets", List.of("true"))).body();
        }
        assertThat(exported).contains("\"Search\"").contains("\"Direct\"").contains("\"ada\"").doesNotContain("t-1")
                .doesNotContain("pbkdf2");
        assertThat(withSecrets).contains("t-1").contains("pbkdf2");

        try (RunningMyai target = new RunningMyai(root.resolve("target"))) {
            String page = target.upload("/tools/backup/import", "file", "backup.json", withSecrets).body();

            assertThat(page).contains("1 LLM services added, 0 replaced; 1 routing strategies added").contains("1 users added")
                    .contains("secrets restored").contains("Your own account was left unchanged");
            try (RunningMyai ada = target.anotherBrowser()) {
                ada.logIn("ada", "lovelace1");
                assertThat(ada.get("/").body()).contains("href=\"/services\"");
            }
            assertThat(target.get("/services").body()).contains("Search");
            assertThat(target.get("/routing").body()).contains("Direct");
            assertThat(target.upload("/tools/backup/import", "file", "backup.json", exported).body())
                    .contains("0 LLM services added, 1 replaced");
            assertThat(target.upload("/tools/backup/import", "file", "x.json", "nope").body()).contains("no readable myai backup");
        }
    }

    @Test
    void showsTheToolsPageToAdminsOnlyAndHidesTheBackupWhenSwitchedOff() throws Exception {
        try (RunningMyai admin = new RunningMyai(root.resolve("source")); RunningMyai ada = admin.anotherBrowser()) {
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");

            assertThat(admin.get("/").body()).contains("href=\"/tools\"");
            assertThat(ada.get("/").body()).doesNotContain("href=\"/tools\"");
            assertThat(ada.get("/tools").statusCode()).isEqualTo(403);
            assertThat(ada.post("/tools/backup/export", Map.of()).statusCode()).isEqualTo(403);

            admin.post("/tools/backup", Map.of());
            assertThat(admin.get("/tools").body()).doesNotContain("Include secrets");
            assertThat(admin.post("/tools/backup/export", Map.of()).statusCode()).isEqualTo(404);
            admin.post("/tools/backup", Map.of("enabled", List.of("true")));
            assertThat(admin.get("/tools").body()).contains("Include secrets");
        }
    }

    private String service(RunningMyai myai, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("generic"), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/") + "/services/".length());
    }
}
