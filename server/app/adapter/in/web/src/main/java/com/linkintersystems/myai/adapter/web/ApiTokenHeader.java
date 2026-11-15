package com.linkintersystems.myai.adapter.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import java.util.Optional;

record ApiTokenHeader(HttpServletRequest request) {

    private static final String BEARER = "Bearer ";

    ApiTokenHeader {
        Objects.requireNonNull(request, "request");
    }

    Optional<String> token() {
        Optional<String> bearer = Optional.ofNullable(request.getHeader("Authorization"))
                .filter(header -> header.regionMatches(true, 0, BEARER, 0, BEARER.length()))
                .map(header -> header.substring(BEARER.length()).strip());
        return bearer.or(() -> Optional.ofNullable(request.getHeader("x-api-key")).map(String::strip))
                .filter(token -> !token.isEmpty());
    }
}
