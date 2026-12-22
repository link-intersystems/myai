package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyPathsSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void redirectsTheFormerMyaiPathsToTheirPathsBelowTheRoot() throws Exception {
        try (RunningMyai myai = new RunningMyai(root)) {
            HttpResponse<String> services = myai.get("/myai/services?view=all");
            HttpResponse<String> home = myai.get("/myai");

            assertThat(services.statusCode()).isEqualTo(301);
            assertThat(services.headers().firstValue("Location")).hasValue("/services?view=all");
            assertThat(home.headers().firstValue("Location")).hasValue("/");
        }
    }
}
