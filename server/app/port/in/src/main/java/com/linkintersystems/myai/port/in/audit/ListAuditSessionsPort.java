package com.linkintersystems.myai.port.in.audit;

import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.util.List;

public interface ListAuditSessionsPort {

    List<AuditSessionSummary> sessions(AuthenticatedUser viewer, AuditSessionFilter filter);
}
