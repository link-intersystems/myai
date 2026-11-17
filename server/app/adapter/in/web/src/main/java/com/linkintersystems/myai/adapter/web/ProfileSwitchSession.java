package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.profile.LlmProfileSwitch;
import com.linkintersystems.myai.port.in.profile.LlmProfileSwitchId;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import java.util.Optional;

final class ProfileSwitchSession {

    private static final String SESSION_ATTRIBUTE = "myai.profile-switch";

    private final HttpServletRequest request;

    ProfileSwitchSession(HttpServletRequest request) {
        this.request = Objects.requireNonNull(request, "request");
    }

    void remember(Optional<LlmProfileSwitch> started) {
        Objects.requireNonNull(started, "started");
        started.ifPresent(run -> request.getSession(true).setAttribute(SESSION_ATTRIBUTE, run.id().value()));
    }

    void forget() {
        Optional.ofNullable(request.getSession(false)).ifPresent(session -> session.removeAttribute(SESSION_ATTRIBUTE));
    }

    boolean startedHere(LlmProfileSwitch run) {
        Objects.requireNonNull(run, "run");
        return Optional.ofNullable(request.getSession(false))
                .map(session -> session.getAttribute(SESSION_ATTRIBUTE))
                .filter(id -> run.id().equals(new LlmProfileSwitchId(String.valueOf(id))))
                .isPresent();
    }
}
