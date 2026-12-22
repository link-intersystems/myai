package com.linkintersystems.myai.adapter.web.certificate;

import java.net.InetAddress;
import java.util.Objects;
import java.util.regex.Pattern;

record SubjectName(String value) {

    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");

    SubjectName {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("A certificate name must not be blank");
        }
    }

    boolean isAddress() {
        return IPV4.matcher(value).matches() || value.contains(":");
    }

    String normalized() {
        return isAddress() ? InetAddress.ofLiteral(value).getHostAddress() : value.toLowerCase();
    }
}
