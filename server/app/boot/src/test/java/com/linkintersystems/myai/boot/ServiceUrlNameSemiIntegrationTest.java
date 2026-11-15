package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServiceUrlNameSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void thePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void servesTheWebInterfaceOfTheRunningOneOfTheServicesSharingAUrlName() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, new ServiceHttpPortMock(), forwarding)) {
            String old = searchService(myai, "Search old");
            String current = searchService(myai, "Search");
            myai.post("/services/" + old + "/start", Map.of());

            String conflict = myai.post("/services/" + current + "/start", Map.of()).body();
            assertThat(conflict).contains("URL name conflict").contains("Search old").contains("value=\"STOP_SAME_URL_NAME\"");
            myai.post("/services/" + current + "/start", Map.of("resolution", List.of("STOP_SAME_URL_NAME")));

            assertThat(myai.get("/services/" + current).body()).contains("/services/search/mcp/");
            myai.get("/services/search/mcp/");
            assertThat(forwarding.forwarded()).extracting(ForwardedRequest::uri).containsExactly(URI.create("http://c2:8000/"));
        }
    }

    private String searchService(RunningMyai myai, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("searxng-mcp"), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        String id = location.substring(location.indexOf("/services/") + "/services/".length());
        myai.post("/services/" + id, Map.of("service-name", List.of(name), "service-url-name", List.of("search"),
                "searxng-url", List.of("http://searxng:8080")));
        return id;
    }
}
