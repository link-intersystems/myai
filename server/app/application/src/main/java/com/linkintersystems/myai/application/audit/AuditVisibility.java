package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.util.Objects;

final class AuditVisibility {

    private final AuthenticatedUser viewer;

    AuditVisibility(AuthenticatedUser viewer) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
    }

    boolean sees(AuditSession session) {
        return viewer.admin() || session.caller().isUser(viewer.name());
    }
}
