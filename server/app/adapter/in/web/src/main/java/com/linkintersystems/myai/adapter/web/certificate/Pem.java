package com.linkintersystems.myai.adapter.web.certificate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

final class Pem {

    private final String type;

    Pem(String type) {
        this.type = Objects.requireNonNull(type, "type");
    }

    byte[] encode(byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der);
        return ("-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n").getBytes(StandardCharsets.US_ASCII);
    }
}
