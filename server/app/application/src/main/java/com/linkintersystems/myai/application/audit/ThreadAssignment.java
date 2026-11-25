package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditThread;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ThreadAssignment {

    private final AuditRepositoryPort repository;

    ThreadAssignment(AuditRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    AuditThread threadOf(AuditSession session, AgentSupport agent, AgentRequest request) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(request, "request");
        Optional<String> clientThreadId = clientThreadId(agent, request);
        if (clientThreadId.isPresent()) {
            return session.threadWithClientId(clientThreadId.get()).orElseGet(() -> session.newThread(clientThreadId));
        }
        return continuedThread(session, agent, request).orElseGet(() -> session.newThread(Optional.empty()));
    }

    private Optional<String> clientThreadId(AgentSupport agent, AgentRequest request) {
        try {
            return agent.threadIds().flatMap(ids -> ids.threadId(request));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private Optional<AuditThread> continuedThread(AuditSession session, AgentSupport agent, AgentRequest request) {
        List<Message> messages = requestMessages(agent, request);
        if (messages.isEmpty()) {
            return Optional.empty();
        }
        return session.threads().reversed().stream()
                .filter(thread -> thread.clientThreadId().isEmpty())
                .filter(thread -> continues(messages, storedMessages(session, thread, agent)))
                .findFirst();
    }

    private List<Message> storedMessages(AuditSession session, AuditThread thread, AgentSupport agent) {
        return repository.latestExchange(session.id(), thread.number())
                .map(stored -> requestMessages(agent, requestOf(stored)))
                .orElse(List.of());
    }

    private boolean continues(List<Message> messages, List<Message> stored) {
        return !stored.isEmpty() && messages.size() >= stored.size() && messages.subList(0, stored.size()).equals(stored);
    }

    private List<Message> requestMessages(AgentSupport agent, AgentRequest request) {
        try {
            return agent.conversations().extract(new AgentExchange(request)).messages();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private AgentRequest requestOf(RecordedExchange exchange) {
        return new AgentRequest(exchange.path(), exchange.requestHeaders(), exchange.requestBody());
    }
}
