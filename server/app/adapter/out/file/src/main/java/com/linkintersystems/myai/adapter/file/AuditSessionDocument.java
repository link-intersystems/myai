package com.linkintersystems.myai.adapter.file;

import java.util.List;

record AuditSessionDocument(String id, String agent, String clientSessionId, String callerKind, String callerName,
        String started, List<ThreadDocument> threads, List<RequestDocument> requests) {

    record ThreadDocument(int number, String clientThreadId) {
    }

    record RequestDocument(String at, long durationMillis, int status, String outcome, int thread, String path,
            String strategy, String service, String model) {
    }
}
