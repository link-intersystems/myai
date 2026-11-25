package com.linkintersystems.myai.adapter.file;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.AuditThread;
import com.linkintersystems.myai.domain.audit.AuditedRequest;
import com.linkintersystems.myai.domain.audit.RequestOutcome;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

final class AuditSessionDocuments {

    AuditSessionDocument document(AuditSession session) {
        return new AuditSessionDocument(session.id().value(), session.agent(), session.clientSessionId().orElse(null),
                session.caller().kind().name(), session.caller().name(), session.started().toString(),
                session.threads().stream().map(this::document).toList(),
                session.requests().stream().map(this::document).toList());
    }

    AuditSession session(AuditSessionDocument document) {
        return new AuditSession(new AuditSessionId(document.id()), document.agent(),
                Optional.ofNullable(document.clientSessionId()),
                new AuditCaller(AuditCaller.Kind.valueOf(document.callerKind()), document.callerName()),
                Instant.parse(document.started()),
                document.threads().stream().map(this::thread).toList(),
                document.requests().stream().map(this::request).toList());
    }

    private AuditSessionDocument.ThreadDocument document(AuditThread thread) {
        return new AuditSessionDocument.ThreadDocument(thread.number(), thread.clientThreadId().orElse(null));
    }

    private AuditSessionDocument.RequestDocument document(AuditedRequest request) {
        return new AuditSessionDocument.RequestDocument(request.at().toString(), request.duration().toMillis(),
                request.status(), request.outcome().name(), request.thread(), request.path(),
                request.strategy().orElse(null), request.service().orElse(null), request.model().orElse(null));
    }

    private AuditThread thread(AuditSessionDocument.ThreadDocument thread) {
        return new AuditThread(thread.number(), Optional.ofNullable(thread.clientThreadId()));
    }

    private AuditedRequest request(AuditSessionDocument.RequestDocument request) {
        return new AuditedRequest(Instant.parse(request.at()), Duration.ofMillis(request.durationMillis()), request.status(),
                RequestOutcome.valueOf(request.outcome()), request.thread(), request.path(),
                Optional.ofNullable(request.strategy()), Optional.ofNullable(request.service()),
                Optional.ofNullable(request.model()));
    }
}
