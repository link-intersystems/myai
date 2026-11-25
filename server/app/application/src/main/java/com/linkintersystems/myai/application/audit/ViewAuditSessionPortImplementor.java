package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.AuditThread;
import com.linkintersystems.myai.domain.audit.AuditedRequest;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.port.in.audit.AuditSessionDetail;
import com.linkintersystems.myai.port.in.audit.ExchangeView;
import com.linkintersystems.myai.port.in.audit.RequestView;
import com.linkintersystems.myai.port.in.audit.ThreadView;
import com.linkintersystems.myai.port.in.audit.ViewAuditSessionPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class ViewAuditSessionPortImplementor implements ViewAuditSessionPort {

    private final AuditRepositoryPort repository;
    private final AgentSupports agents;

    public ViewAuditSessionPortImplementor(AuditRepositoryPort repository, AgentSupports agents) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.agents = Objects.requireNonNull(agents, "agents");
    }

    @Override
    public Optional<AuditSessionDetail> session(AuthenticatedUser viewer, String id) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(id, "id");
        return sessionId(id).flatMap(repository::session)
                .filter(new AuditVisibility(viewer)::sees)
                .map(this::detail);
    }

    private Optional<AuditSessionId> sessionId(String id) {
        try {
            return Optional.of(new AuditSessionId(id));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private AuditSessionDetail detail(AuditSession session) {
        return new AuditSessionDetail(new AuditSessionSummaries(agents, repository).of(session), session.clientSessionId(),
                session.threads().stream().map(thread -> threadView(session, thread)).toList());
    }

    private ThreadView threadView(AuditSession session, AuditThread thread) {
        Optional<RecordedExchange> latest = repository.latestExchange(session.id(), thread.number());
        Conversation conversation = latest.map(exchange -> conversation(session.agent(), exchange)).orElse(Conversation.EMPTY);
        List<RequestView> requests = session.requests().stream()
                .filter(request -> request.thread() == thread.number())
                .map(this::requestView)
                .toList();
        return new ThreadView(thread.number(), thread.clientThreadId(), new ConversationViews().of(conversation.messages()),
                conversation.metadata(), requests, latest.map(this::exchangeView));
    }

    private Conversation conversation(String agent, RecordedExchange exchange) {
        AgentSupport support = agents.find(agent).orElse(UnrecognizedAgent.INSTANCE);
        AgentRequest request = new AgentRequest(exchange.path(), exchange.requestHeaders(), exchange.requestBody());
        try {
            return support.conversations().extract(new AgentExchange(request, exchange.responseBody()));
        } catch (RuntimeException e) {
            return Conversation.EMPTY;
        }
    }

    private RequestView requestView(AuditedRequest request) {
        return new RequestView(request.at(), request.duration().toMillis(), request.status(), request.outcome().name().toLowerCase(Locale.ROOT),
                request.path(), request.strategy().orElse(""), request.service().orElse(""), request.model().orElse(""));
    }

    private ExchangeView exchangeView(RecordedExchange exchange) {
        return new ExchangeView(exchange.path(), exchange.requestHeaders(), text(exchange.requestBody()), exchange.status(),
                exchange.responseHeaders(), text(exchange.responseBody()));
    }

    private String text(byte[] body) {
        return new String(body, StandardCharsets.UTF_8);
    }
}
