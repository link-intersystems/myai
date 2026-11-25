package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

final class AuditSessionKeys {

    private static final int HASH_LENGTH = 32;

    AuditSessionId forClientSession(String agent, AuditCaller caller, String clientSessionId) {
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(caller, "caller");
        Objects.requireNonNull(clientSessionId, "clientSessionId");
        String hash = sha256(agent + "\n" + caller.kind() + "\n" + caller.name() + "\n" + clientSessionId);
        return new AuditSessionId(agent + "-" + hash.substring(0, HASH_LENGTH));
    }

    AuditSessionId generated(String agent) {
        return new AuditSessionId(Objects.requireNonNull(agent, "agent") + "-" + UUID.randomUUID());
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
