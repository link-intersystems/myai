package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.router.RouterCaller;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import java.util.Optional;

final class RouterCallerAttribute {

    private static final String NAME = "myai.routerCaller";

    private final HttpServletRequest request;

    RouterCallerAttribute(HttpServletRequest request) {
        this.request = Objects.requireNonNull(request, "request");
    }

    void set(RouterCaller caller) {
        request.setAttribute(NAME, Objects.requireNonNull(caller, "caller"));
    }

    RouterCaller get() {
        return Optional.ofNullable(request.getAttribute(NAME)).map(RouterCaller.class::cast).orElse(RouterCaller.ANONYMOUS);
    }
}
