package com.linkintersystems.myai.port.in.audit;

import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.util.Optional;

public interface ViewAuditSessionPort {

    Optional<AuditSessionDetail> session(AuthenticatedUser viewer, String id);
}
