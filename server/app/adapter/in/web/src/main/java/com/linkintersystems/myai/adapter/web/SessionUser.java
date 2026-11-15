package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

final class SessionUser {

    static final String REQUEST_ATTRIBUTE = "currentUser";
    private static final String SESSION_ATTRIBUTE = "myai.user";

    private final HttpServletRequest request;

    SessionUser(HttpServletRequest request) {
        this.request = Objects.requireNonNull(request, "request");
    }

    Optional<String> name() {
        return Optional.ofNullable(request.getSession(false))
                .map(session -> session.getAttribute(SESSION_ATTRIBUTE))
                .map(String::valueOf);
    }

    Optional<Instant> expiresAt() {
        return Optional.ofNullable(request.getSession(false))
                .filter(session -> session.getMaxInactiveInterval() > 0)
                .map(session -> Instant.now().plusSeconds(session.getMaxInactiveInterval()));
    }

    void logIn(AuthenticatedUser user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(SESSION_ATTRIBUTE, user.name());
    }

    void logOut() {
        Optional.ofNullable(request.getSession(false)).ifPresent(HttpSession::invalidate);
    }

    AuthenticatedUser current() {
        return (AuthenticatedUser) request.getAttribute(REQUEST_ATTRIBUTE);
    }
}
