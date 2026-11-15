package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPortMock;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretsPageSemiIntegrationTest {

    private static final String SECRET = "ghp_s3cretToken";

    @TempDir
    private Path root;

    @Test
    void savesReplacesAndRemovesARegistryCredentialWithoutEverShowingItsSecret() throws Exception {
        try (RunningMyai admin = new RunningMyai(root)) {
            assertThat(admin.get("/").body()).contains("href=\"/secrets\"");
            assertThat(admin.get("/secrets").body()).contains("No registry credentials yet");

            assertThat(save(admin, "ghcr.io", "octocat", SECRET).statusCode()).isEqualTo(302);
            String page = admin.get("/secrets").body();
            assertThat(page).contains("Saved the registry credential for ghcr.io.").contains("octocat").doesNotContain(SECRET);
            assertThat(Files.readString(root.resolve("data/secrets/registry-credentials.json"))).contains(SECRET);

            assertThat(admin.get("/secrets?replace=ghcr.io").body()).contains("Replace a registry credential")
                    .contains("value=\"octocat\"").doesNotContain(SECRET);

            admin.post("/secrets/registry-credentials/remove", Map.of("registry", List.of("ghcr.io")));
            assertThat(admin.get("/secrets").body()).contains("Removed the registry credential for ghcr.io.")
                    .contains("No registry credentials yet");
        }
    }

    @Test
    void savesNothingWhenTheRegistryRejectsTheLogin() throws Exception {
        try (RunningMyai admin = new RunningMyai(root)) {
            admin.bean(RegistryLoginPortMock.class).answer(new RegistryHost("ghcr.io"),
                    new RegistryLoginResult.Rejected("ghcr.io rejected the user name or the password or access token"));

            save(admin, "ghcr.io", "octocat", SECRET);

            String page = admin.get("/secrets").body();
            assertThat(page).contains("Login failed: ghcr.io rejected the user name or the password or access token. Nothing was saved.")
                    .contains("No registry credentials yet").contains("value=\"octocat\"").doesNotContain(SECRET);
        }
    }

    @Test
    void showsTheSecretsPageToAdminsOnly() throws Exception {
        try (RunningMyai admin = new RunningMyai(root); RunningMyai ada = admin.anotherBrowser()) {
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");

            assertThat(ada.get("/").body()).doesNotContain("href=\"/secrets\"");
            assertThat(ada.get("/secrets").statusCode()).isEqualTo(403);
            assertThat(save(ada, "ghcr.io", "octocat", SECRET).statusCode()).isEqualTo(403);
        }
    }

    private HttpResponse<String> save(RunningMyai myai, String registry, String userName, String secret) throws Exception {
        return myai.post("/secrets/registry-credentials",
                Map.of("registry", List.of(registry), "userName", List.of(userName), "secret", List.of(secret)));
    }
}
