package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditThread;
import com.linkintersystems.myai.domain.audit.AuditedRequest;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.domain.audit.RecordedHeaders;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterCaller;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPort;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;

public final class AuditRecorder {

    private static final System.Logger LOG = System.getLogger(AuditRecorder.class.getName());

    private final AuditSettingsPort settings;
    private final AuditRepositoryPort repository;
    private final AgentSupports agents;
    private final Executor writer;

    public AuditRecorder(AuditSettingsPort settings, AuditRepositoryPort repository, AgentSupports agents, Executor writer) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.agents = Objects.requireNonNull(agents, "agents");
        this.writer = Objects.requireNonNull(writer, "writer");
    }

    boolean records(RouterRequest request) {
        Objects.requireNonNull(request, "request");
        return new InferencePath(request.method(), request.path()).matches() && settings.enabled();
    }

    void record(AuditedExchange exchange) {
        Objects.requireNonNull(exchange, "exchange");
        writer.execute(() -> {
            try {
                write(exchange);
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "Cannot record a router request in the audit log", e);
            }
        });
    }

    private void write(AuditedExchange exchange) {
        RouterRequest request = exchange.request();
        AgentRequest agentRequest = new AgentRequest(request.path(), request.headers(), request.body());
        AgentSupport agent = agents.of(agentRequest);
        AuditSession session = new AuditSessionFinder(repository).sessionFor(agent.id().value(), callerOf(request.caller()),
                clientSessionId(agent, agentRequest), exchange.at());
        AuditThread thread = new ThreadAssignment(repository).threadOf(session, agent, agentRequest);
        repository.saveLatestExchange(session.id(), thread.number(), recorded(exchange));
        repository.save(session.with(thread, audited(exchange, thread)));
    }

    private Optional<String> clientSessionId(AgentSupport agent, AgentRequest request) {
        try {
            return agent.sessionIds().sessionId(request);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private AuditCaller callerOf(RouterCaller caller) {
        return new AuditCaller(AuditCaller.Kind.valueOf(caller.kind().name()), caller.name());
    }

    private RecordedExchange recorded(AuditedExchange exchange) {
        RouterRequest request = exchange.request();
        return new RecordedExchange(request.path(), new RecordedHeaders(request.headers()).withoutCredentials(),
                request.body(), exchange.status(), new RecordedHeaders(exchange.responseHeaders()).withoutCredentials(),
                exchange.responseBody());
    }

    private AuditedRequest audited(AuditedExchange exchange, AuditThread thread) {
        Optional<RoutedTo> routed = exchange.routed();
        return new AuditedRequest(exchange.at(), exchange.duration(), exchange.status(), exchange.outcome(), thread.number(),
                exchange.request().path(), routed.map(RoutedTo::strategy), routed.map(RoutedTo::service),
                routed.flatMap(RoutedTo::model));
    }
}
