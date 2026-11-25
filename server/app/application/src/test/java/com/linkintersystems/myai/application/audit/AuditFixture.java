package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import com.linkintersystems.myai.port.out.audit.AuditAdminLogPortMock;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPortMock;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class AuditFixture {

    final AuditSettingsPortMock settings = new AuditSettingsPortMock();
    final AuditRepositoryPortMock repository = new AuditRepositoryPortMock();
    final AuditAdminLogPortMock adminLog = new AuditAdminLogPortMock();
    final PluginRegistry plugins = new PluginRegistry();
    final AgentSupports agents = new AgentSupports(plugins);
    private Instant now = Instant.parse("2026-11-25T10:00:00Z");

    AuditFixture() {
        plugins.register(List.of(new LoadedPlugin(new PluginDescriptor(new PluginId("agents"), new PluginVersion("1.0"),
                new PluginApiVersion("1.0")), new FakeAgentPlugin(), new PluginResourcesMock())));
        settings.save(true);
    }

    Clock clock() {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        };
    }

    void advance(Duration duration) {
        now = now.plus(duration);
    }

    RouteRequestPort auditedRouter(String answer) {
        RouteRequestPort router = (request, response) -> {
            response.routed(new RoutedTo("Main", "ollama", Optional.of("qwen")));
            try (OutputStream out = response.start(200, Map.of("Content-Type", "text/event-stream"))) {
                out.write(answer.getBytes(StandardCharsets.UTF_8));
            }
        };
        return new AuditingRouteRequestPort(router, recorder(), clock());
    }

    AuditRecorder recorder() {
        return new AuditRecorder(settings, repository, agents, Runnable::run);
    }

    void send(RouteRequestPort router, RouterCaller caller, Map<String, String> headers, String body) throws IOException {
        router.route(new RouterRequest("POST", "/v1/messages", headers, body.getBytes(StandardCharsets.UTF_8), caller),
                (status, responseHeaders) -> OutputStream.nullOutputStream());
    }

    RouterResponse discarding() {
        return (status, headers) -> OutputStream.nullOutputStream();
    }
}
