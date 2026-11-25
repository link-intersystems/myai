package com.linkintersystems.myai.domain.audit;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public record AuditSession(AuditSessionId id, String agent, Optional<String> clientSessionId, AuditCaller caller,
        Instant started, List<AuditThread> threads, List<AuditedRequest> requests) {

    public AuditSession {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(clientSessionId, "clientSessionId");
        Objects.requireNonNull(caller, "caller");
        Objects.requireNonNull(started, "started");
        threads = List.copyOf(Objects.requireNonNull(threads, "threads"));
        requests = List.copyOf(Objects.requireNonNull(requests, "requests"));
    }

    public AuditSession(AuditSessionId id, String agent, Optional<String> clientSessionId, AuditCaller caller,
            Instant started) {
        this(id, agent, clientSessionId, caller, started, List.of(), List.of());
    }

    public Instant lastActivity() {
        return requests.stream().map(AuditedRequest::at).max(Instant::compareTo).orElse(started);
    }

    public boolean activeWithin(Duration gap, Instant now) {
        return !lastActivity().plus(Objects.requireNonNull(gap, "gap")).isBefore(Objects.requireNonNull(now, "now"));
    }

    public Set<String> models() {
        Set<String> models = new TreeSet<>();
        requests.forEach(request -> request.model().ifPresent(models::add));
        return models;
    }

    public Optional<AuditThread> threadWithClientId(String clientThreadId) {
        Objects.requireNonNull(clientThreadId, "clientThreadId");
        return threads.stream().filter(thread -> thread.clientThreadId().filter(clientThreadId::equals).isPresent())
                .findFirst();
    }

    public AuditThread newThread(Optional<String> clientThreadId) {
        return new AuditThread(threads.size() + 1, Objects.requireNonNull(clientThreadId, "clientThreadId"));
    }

    public AuditSession with(AuditThread thread, AuditedRequest request) {
        Objects.requireNonNull(thread, "thread");
        Objects.requireNonNull(request, "request");
        if (request.thread() != thread.number()) {
            throw new IllegalArgumentException("The request belongs to thread " + request.thread() + ", not " + thread.number());
        }
        List<AuditThread> updatedThreads = new ArrayList<>(threads);
        if (threads.stream().noneMatch(existing -> existing.number() == thread.number())) {
            updatedThreads.add(thread);
        }
        List<AuditedRequest> updatedRequests = new ArrayList<>(requests);
        updatedRequests.add(request);
        return new AuditSession(id, agent, clientSessionId, caller, started, updatedThreads, updatedRequests);
    }
}
