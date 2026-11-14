package com.linkintersystems.myai.adapter.web;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

record AttachmentHeader(String fileName) {

    AttachmentHeader {
        Objects.requireNonNull(fileName, "fileName");
    }

    String value() {
        String plain = fileName.replaceAll("[^\\x20-\\x7e]|[\"\\\\]", "_");
        if (plain.equals(fileName)) {
            return "attachment; filename=\"" + plain + "\"";
        }
        return "attachment; filename=\"" + plain + "\"; filename*=UTF-8''"
                + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
