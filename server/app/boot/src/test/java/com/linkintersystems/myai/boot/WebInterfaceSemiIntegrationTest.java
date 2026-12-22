package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WebInterfaceSemiIntegrationTest {

    private static final String WEB = "/services/1e596f7d-ec5e-4637-9d1a-f4498e9e2ecd/web";

    @TempDir
    private Path root;

    @Test
    void embedsAWebInterfaceBelowTheTopBarOnlyWhenAskedTo() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String page = myai.get(WEB + "/?embed=true").body();

            assertThat(page).contains("<iframe src=\"" + WEB + "/\"").contains("<a href=\"/routing\">Routing</a>");
            assertThat(myai.get(WEB + "/").statusCode()).as("unknown service").isEqualTo(503);
            assertThat(myai.get(WEB + "/app.js?embed=true&v=1").body()).contains("<iframe src=\"" + WEB + "/app.js?v=1\"");
            assertThat(myai.get("/").body()).as("the root stays myai's").contains("Services");
        }
    }

    @Test
    void addsTheTrailingSlashSoRelativeLinksWork() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            HttpResponse<String> redirect = myai.get(WEB + "?embed=true");

            assertThat(redirect.statusCode()).isEqualTo(302);
            assertThat(redirect.headers().firstValue("Location")).contains("web/?embed=true");
        }
    }

    @Test
    void letsTheAdminSwitchEmbeddedLinksOff() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(myai.get("/users?tab=settings").body()).contains("name=\"framed\" value=\"true\" checked");
            myai.post("/users/web-interfaces", Map.of());
            assertThat(myai.get("/users?tab=settings").body()).contains("name=\"framed\" value=\"true\">");
            myai.post("/users/web-interfaces", Map.of("framed", List.of("true")));
            assertThat(myai.get("/users?tab=settings").body()).contains("name=\"framed\" value=\"true\" checked");
        }
    }
}
