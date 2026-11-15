package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.ApiTokenHash;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Objects;

final class ApiTokens {

    private final String prefix;

    ApiTokens() {
        this("myai_");
    }

    ApiTokens(String prefix) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
    }

    String generate() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return prefix + HexFormat.of().formatHex(bytes);
    }

    ApiTokenHash hash(String token) {
        return new ApiTokenHash(new Sha256().hex(token));
    }

    boolean matches(ApiTokenHash expected, ApiTokenHash actual) {
        return MessageDigest.isEqual(expected.value().getBytes(StandardCharsets.UTF_8), actual.value().getBytes(StandardCharsets.UTF_8));
    }
}
