package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WebInterfaceSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void framesAWebInterfaceBelowTheTopBarWithADirectLinkUnlessTheAdminSwitchedItOff() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            String page = myai.get("/services/1e596f7d-ec5e-4637-9d1a-f4498e9e2ecd/web/").body();

            assertThat(page).contains("<iframe src=\"direct/\"").contains("<a href=\"direct/\" target=\"_blank\" rel=\"noopener\">open direct")
                    .contains("<a href=\"/routing\">Routing</a>");
            assertThat(myai.get("/services/1e596f7d-ec5e-4637-9d1a-f4498e9e2ecd/web/direct/").statusCode()).as("unknown service")
                    .isEqualTo(503);
            assertThat(myai.get("/").body()).as("the root stays myai's").contains("LLM services");

            myai.post("/users/web-interfaces", Map.of());
            HttpResponse<String> direct = myai.get("/services/1e596f7d-ec5e-4637-9d1a-f4498e9e2ecd/web/");

            assertThat(direct.statusCode()).isEqualTo(302);
            assertThat(direct.headers().firstValue("Location")).contains("direct/");
            assertThat(myai.get("/users").body()).contains("name=\"framed\" value=\"true\">");
            myai.post("/users/web-interfaces", Map.of("framed", List.of("true")));
            assertThat(myai.get("/services/1e596f7d-ec5e-4637-9d1a-f4498e9e2ecd/web/").statusCode()).isEqualTo(200);
        }
    }
}
