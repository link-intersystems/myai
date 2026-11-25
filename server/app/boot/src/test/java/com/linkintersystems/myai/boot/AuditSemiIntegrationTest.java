package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuditSemiIntegrationTest {

    private static final String SESSION = "3052348e-ea59-462a-bfdd-03505576e77c";
    private static final String MESSAGE = "{\"model\":\"m\",\"stream\":true,\"messages\":[{\"role\":\"user\",\"content\":\"What is myai?\"}]}";
    private static final String ANSWER = """
            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"A local inference server."}}

            """;
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser("admin", true);

    @TempDir
    private Path root;

    private final ForwardingPortMock forwarding = new ForwardingPortMock();

    @BeforeEach
    void bundlePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        new TestPluginJar("1.0").writeTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
        forwarding.respond(200, Map.of("Content-Type", "text/event-stream"), ANSWER);
    }

    @Test
    void recordsNothingWhileTheAuditLogIsOffByDefault() throws Exception {
        try (RunningMyai myai = routing()) {
            assertThat(claudeCode(myai).statusCode()).isEqualTo(200);

            assertThat(myai.get("/audit").body()).contains("The audit log is off").contains("No audit sessions.");
            assertThat(root.resolve("data/audit/sessions")).doesNotExist();
        }
    }

    @Test
    void recordsAClaudeCodeConversationAndShowsItOnTheAuditPages() throws Exception {
        try (RunningMyai myai = routing()) {
            assertThat(myai.post("/audit/enabled", Map.of("enabled", List.of("true"))).statusCode()).isEqualTo(302);

            HttpResponse<String> response = claudeCode(myai);

            assertThat(response.body()).isEqualTo(ANSWER);
            AuditSessionSummary session = awaitSession(myai);
            assertThat(session.agent()).isEqualTo("Claude Code");
            assertThat(session.caller()).isEqualTo("admin");
            assertThat(session.models()).containsExactly("greeted");
            assertThat(myai.get("/audit").body()).contains("The audit log is on").contains("Claude Code")
                    .doesNotContain("on disk").contains("1 audit sessions (all), ").contains("<th>Size</th>")
                    .contains("switched the audit log on");
            String page = myai.get("/audit/sessions/" + session.id()).body();
            assertThat(page).contains("What is myai?").contains("A local inference server.").contains(SESSION);
            assertThat(page).doesNotContain(myai.apiToken());
        }
    }

    @Test
    void exportsAndDeletesTheFilteredAuditSessions() throws Exception {
        try (RunningMyai myai = routing()) {
            myai.post("/audit/enabled", Map.of("enabled", List.of("true")));
            claudeCode(myai);
            AuditSessionSummary session = awaitSession(myai);
            assertThat(myai.get("/audit?days=1").body()).contains("No audit sessions.");
            assertThat(myai.get("/audit?agent=claude-code").body()).contains("1 audit sessions of agent claude-code")
                    .contains("Export").contains("Delete");

            HttpResponse<String> export = myai.get("/audit/export?agent=claude-code");

            assertThat(export.statusCode()).isEqualTo(200);
            assertThat(export.headers().firstValue("Content-Type")).hasValue("application/zip");
            assertThat(export.body()).contains(session.id() + "/session.json");
            assertThat(myai.post("/audit/deletion", Map.of("agent", List.of("claude-code"))).statusCode()).isEqualTo(302);
            assertThat(myai.get("/audit").body()).contains("No audit sessions.")
                    .contains("exported 1 audit sessions of agent claude-code")
                    .contains("deleted 1 audit sessions of agent claude-code");
        }
    }

    private RunningMyai routing() throws Exception {
        RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), new ServiceHttpPortMock(), forwarding);
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("greeting"), "name", List.of("Hello")));
        String location = created.headers().firstValue("Location").orElseThrow();
        myai.post(location.substring(location.indexOf("/services/")) + "/start", Map.of());
        myai.post(myai.routingStrategy("greeting-routing", "Greeting") + "/activate", Map.of());
        return myai;
    }

    private HttpResponse<String> claudeCode(RunningMyai myai) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(myai.baseUrl() + "/router/v1/messages?beta=true"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + myai.apiToken())
                    .header("X-Claude-Code-Session-Id", SESSION)
                    .POST(HttpRequest.BodyPublishers.ofString(MESSAGE))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private AuditSessionSummary awaitSession(RunningMyai myai) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        ListAuditSessionsPort sessions = myai.bean(ListAuditSessionsPort.class);
        while (Instant.now().isBefore(deadline)) {
            List<AuditSessionSummary> recorded = sessions.sessions(ADMIN, AuditSessionFilter.NONE);
            if (!recorded.isEmpty() && recorded.getFirst().requests() > 0) {
                return recorded.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No audit session was recorded");
    }
}
