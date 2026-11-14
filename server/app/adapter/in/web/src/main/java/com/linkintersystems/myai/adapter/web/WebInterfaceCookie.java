package com.linkintersystems.myai.adapter.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

final class WebInterfaceCookie {

    private static final String NAME = "MYAI_WEB_INTERFACE";

    private final HttpServletRequest request;

    WebInterfaceCookie(HttpServletRequest request) {
        this.request = Objects.requireNonNull(request, "request");
    }

    Optional<String> serviceId() {
        return Optional.ofNullable(request.getCookies()).stream().flatMap(Arrays::stream)
                .filter(cookie -> cookie.getName().equals(NAME))
                .map(Cookie::getValue)
                .filter(value -> value.matches("[a-z0-9]+(-[a-z0-9]+)*"))
                .findFirst();
    }

    void set(HttpServletResponse response, String serviceId) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, serviceId).path("/").httpOnly(true)
                .secure(request.isSecure()).sameSite("Lax").build().toString());
    }
}
