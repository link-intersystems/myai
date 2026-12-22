package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UsersSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void savesAllSettingsWithOneSave() throws Exception {
        try (RunningMyai admin = new RunningMyai(root)) {
            assertThat(admin.get("/users").body()).contains(">User settings</a>").contains("aria-current=\"page\" class=\"active\">Users</a>")
                    .doesNotContain("id=\"settings\"").contains("<table class=\"trailing-actions\">");
            assertThat(admin.get("/users?tab=settings").body()).contains("id=\"settings\"")
                    .containsOnlyOnce("<button type=\"submit\">Save</button>").doesNotContain("trailing-actions");

            HttpResponse<String> saved = admin.post("/users/settings", settings("7", "true"));

            assertThat(saved.headers().firstValue("Location")).hasValueSatisfying(location -> assertThat(location).endsWith("/users?tab=settings&saved"));
            String page = admin.get("/users?tab=settings&saved").body();
            assertThat(page).contains("Settings saved.").contains("aria-current=\"page\" class=\"active\">User settings</a>")
                    .contains("value=\"AUTOMATIC_APPROVAL\" selected").contains("name=\"rememberDays\" type=\"number\" min=\"1\" max=\"365\" required value=\"7\"")
                    .contains("name=\"anonymous\" value=\"true\" checked").contains("name=\"framed\" value=\"true\" checked");
        }
    }

    @Test
    void savesNoSettingWhenOneIsInvalid() throws Exception {
        try (RunningMyai admin = new RunningMyai(root)) {
            String page = admin.post("/users/settings", settings("forever", "true")).body();

            assertThat(page).contains("Remember me lasts 1 to 365 days").contains("id=\"settings\"");
            assertThat(admin.get("/users?tab=settings").body()).doesNotContain("name=\"anonymous\" value=\"true\" checked")
                    .contains("value=\"DISABLED\" selected");
        }
    }

    private Map<String, List<String>> settings(String rememberDays, String anonymous) {
        return Map.ofEntries(Map.entry("mode", List.of("AUTOMATIC_APPROVAL")), Map.entry("rememberMe", List.of("true")),
                Map.entry("rememberDays", List.of(rememberDays)), Map.entry("framed", List.of("true")),
                Map.entry("bound", List.of("true")), Map.entry("containerFiles", List.of("true")),
                Map.entry("budgetSeconds", List.of("10")), Map.entry("budgetMegabytes", List.of("64")),
                Map.entry("previewKilobytes", List.of("64")), Map.entry("maxEntries", List.of("1000")),
                Map.entry("anonymous", List.of(anonymous)));
    }

    @Test
    void registersUsersOnlyAfterTheAdminOpenedRegistrationAndApprovedThem() throws Exception {
        try (RunningMyai admin = new RunningMyai(root); RunningMyai visitor = admin.anotherBrowser()) {
            assertThat(visitor.get("/register").body()).contains("Registration is closed");

            admin.post("/users/registration", Map.of("mode", List.of("MANUAL_APPROVAL")));
            visitor.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));

            assertThat(visitor.logIn("ada", "lovelace1").body()).contains("not approved yet");
            assertThat(admin.get("/users").body()).contains("ada").contains("awaiting approval");
            admin.post("/users/ada/approve", Map.of());
            assertThat(visitor.logIn("ada", "lovelace1").statusCode()).isEqualTo(302);
            assertThat(visitor.get("/").body()).contains("Services").doesNotContain("href=\"/users\"");
            assertThat(visitor.get("/users").statusCode()).isEqualTo(403);
        }
    }

    @Test
    void givesAUserAdminAccessOnceAnAdminChangedTheRoleAndTakesItAwayAgain() throws Exception {
        try (RunningMyai admin = new RunningMyai(root); RunningMyai ada = admin.anotherBrowser()) {
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");
            assertThat(admin.get("/users").body()).contains("Make admin");

            assertThat(admin.post("/users/ada/role", Map.of("role", List.of("ADMIN"))).statusCode()).isEqualTo(302);
            assertThat(ada.get("/users").statusCode()).isEqualTo(200);
            assertThat(ada.post("/users/ada/role", Map.of("role", List.of("USER"))).body()).contains("You cannot change your own role");

            admin.post("/users/ada/role", Map.of("role", List.of("USER")));
            assertThat(ada.get("/users").statusCode()).isEqualTo(403);
        }
    }

    @Test
    void refusesAUserTheAdminPagesHoweverTheirPathIsSpelled() throws Exception {
        try (RunningMyai admin = new RunningMyai(root); RunningMyai ada = admin.anotherBrowser()) {
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");
            List<String> adminPages = List.of("/users;x", "/%75sers", "/secrets;x", "/%73ecrets", "/tools;x", "/%74ools",
                    "/image-updates;x", "/%69mage-updates", "/profiles;x/warnings", "/%70rofiles/warnings",
                    "/services/s1;x/files", "/services/s1/%66iles");

            assertThat(admin.get("/users;x").statusCode()).isEqualTo(200);
            assertThat(admin.get("/%75sers").statusCode()).isEqualTo(200);
            for (String page : adminPages) {
                assertThat(ada.get(page).statusCode()).as(page).isEqualTo(403);
            }
            assertThat(ada.post("/profiles;x", Map.of("name", List.of("Coding"))).statusCode()).isEqualTo(403);
            assertThat(ada.post("/%70rofiles", Map.of("name", List.of("Coding"))).statusCode()).isEqualTo(403);
        }
    }

    @Test
    void letsAnAdminSetThePasswordOfAUserButNoUserOneOfAnother() throws Exception {
        try (RunningMyai admin = new RunningMyai(root); RunningMyai ada = admin.anotherBrowser(); RunningMyai again = admin.anotherBrowser()) {
            admin.post("/users/registration", Map.of("mode", List.of("AUTOMATIC_APPROVAL")));
            ada.post("/register", Map.of("name", List.of("ada"), "password", List.of("lovelace1"), "repeated", List.of("lovelace1")));
            ada.logIn("ada", "lovelace1");

            assertThat(admin.post("/users/ada/password", Map.of("password", List.of("short"))).body()).contains("at least 8 characters");
            assertThat(admin.post("/users/ada/password", Map.of("password", List.of("babbage12"))).statusCode()).isEqualTo(302);
            assertThat(admin.get("/users?password=ada").body()).contains("password set");
            assertThat(ada.post("/users/admin/password", Map.of("password", List.of("taken-over"))).statusCode()).isEqualTo(403);

            again.logIn("ada", "babbage12");
            assertThat(again.get("/").body()).contains("href=\"/services\"");
        }
    }

    @Test
    void withdrawsTheInitialAdminPasswordOnceTheAdminChangedIt() throws Exception {
        try (RunningMyai admin = new RunningMyai(root)) {
            String initial = admin.initialAdminPassword();

            admin.post("/account/password", Map.of("current", List.of(initial), "changed", List.of("s3cret-pass"),
                    "repeated", List.of("s3cret-pass")));

            assertThat(Files.exists(root.resolve("data/secrets/initial-admin-password"))).isFalse();
            assertThat(admin.logIn("admin", initial).body()).contains("Wrong user name or password");
            assertThat(admin.logIn("admin", "s3cret-pass").statusCode()).isEqualTo(302);
        }
    }

    @Test
    void acceptsRouterRequestsOnlyWithTheCurrentApiTokenOfAUser() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(router(myai, "").statusCode()).isEqualTo(401);
            assertThat(router(myai, "myai_wrong").statusCode()).isEqualTo(401);
            String token = myai.apiToken();

            assertThat(router(myai, token).statusCode()).isNotEqualTo(401);
            assertThat(myai.apiToken()).isNotEqualTo(token);
            assertThat(router(myai, token).statusCode()).isEqualTo(401);
        }
    }

    @Test
    void acceptsRouterRequestsWithoutTokenOnceTheAdminAllowsAnonymousAccess() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            myai.post("/users/router-access", Map.of("anonymous", List.of("true")));
            assertThat(router(myai, "").statusCode()).isNotEqualTo(401);
            assertThat(myai.get("/users?tab=settings").body()).contains("name=\"anonymous\" value=\"true\" checked");

            myai.post("/users/router-access", Map.of());

            assertThat(router(myai, "").statusCode()).isEqualTo(401);
        }
    }

    @Test
    void remembersALoginForTheDurationTheAdminConfiguredUntilLogout() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            myai.post("/users/remember-me", Map.of("enabled", List.of("true"), "days", List.of("7"), "renewOnUse", List.of("true")));
            assertThat(myai.get("/login").body()).contains("Remember me (7 days after the last visit)");

            HttpResponse<String> login = myai.post("/login", Map.of("name", List.of("admin"),
                    "password", List.of(myai.initialAdminPassword()), "remember", List.of("true")));
            String cookie = login.headers().allValues("Set-Cookie").stream().filter(value -> value.startsWith("MYAI_REMEMBER="))
                    .findFirst().orElseThrow();

            assertThat(cookie).contains("Max-Age=604800").contains("HttpOnly").contains("SameSite=Lax");
            String remembered = cookie.substring(0, cookie.indexOf(';'));
            HttpResponse<String> recalled = withCookie(myai, remembered);
            assertThat(recalled.statusCode()).isEqualTo(200);
            assertThat(recalled.body()).contains("class=\"muted login-timer\" data-login-expires=\"");
            assertThat(recalled.headers().firstValue("X-Myai-Login-Expires")).isPresent();
            HttpResponse<String> besideAStaleCookie = withCookie(myai, "MYAI_REMEMBER=remember_stale; " + remembered);
            assertThat(besideAStaleCookie.statusCode()).as("a stale remember cookie sent first").isEqualTo(200);
            assertThat(besideAStaleCookie.headers().allValues("Set-Cookie")).anySatisfy(value -> assertThat(value).startsWith(remembered + ";"));
            myai.post("/logout", Map.of(), "Cookie", remembered);
            assertThat(withCookie(myai, remembered).statusCode()).isEqualTo(302);

            myai.logIn("admin", myai.initialAdminPassword());
            myai.post("/users/remember-me", Map.of("days", List.of("7")));
            assertThat(myai.get("/login").body()).doesNotContain("Remember me (");
        }
    }

    private HttpResponse<String> withCookie(RunningMyai myai, String cookie) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/")).header("Cookie", cookie).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> router(RunningMyai myai, String token) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/models")).GET();
            if (!token.isEmpty()) {
                request.header("Authorization", "Bearer " + token);
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
