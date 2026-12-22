package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NavigationSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void marksThePageOfTheTopBarThatIsShown() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            assertThat(navigationOf(myai.get("/").body())).containsOnlyOnce("aria-current=\"page\"")
                    .contains("href=\"/\" aria-current=\"page\" class=\"active\">Dashboard</a>");
            assertThat(navigationOf(myai.get("/devices").body())).containsOnlyOnce("aria-current=\"page\"")
                    .contains("href=\"/devices\" aria-current=\"page\" class=\"active\">Devices</a>");
            assertThat(navigationOf(myai.get("/users?tab=settings").body()))
                    .contains("href=\"/users\" aria-current=\"page\" class=\"active\">Users</a>");
            assertThat(navigationOf(myai.get("/account").body())).doesNotContain("aria-current");
        }
    }

    private String navigationOf(String page) {
        int start = page.indexOf("<nav th");
        int from = start >= 0 ? start : page.indexOf("<nav>");
        return page.substring(from, page.indexOf("</nav>", from));
    }
}
