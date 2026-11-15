package com.linkintersystems.myai.adapter.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

final class RememberMeCookie {

    private static final String NAME = "MYAI_REMEMBER";

    private final HttpServletRequest request;
    private final HttpServletResponse response;

    RememberMeCookie(HttpServletRequest request, HttpServletResponse response) {
        this.request = Objects.requireNonNull(request, "request");
        this.response = Objects.requireNonNull(response, "response");
    }

    List<String> tokens() {
        return Optional.ofNullable(request.getCookies()).stream().flatMap(Arrays::stream)
                .filter(cookie -> cookie.getName().equals(NAME))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank())
                .toList();
    }

    void set(String token, Duration lifetime) {
        write(token, lifetime);
    }

    void clear() {
        write("", Duration.ZERO);
    }

    private void write(String value, Duration lifetime) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, value).path("/").maxAge(lifetime)
                .httpOnly(true).secure(request.isSecure()).sameSite("Lax").build().toString());
    }
}
