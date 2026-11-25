package com.linkintersystems.myai.port.in.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.util.List;

public interface AdministerAuditLogPort {

    boolean enabled();

    void enable(boolean enabled, AuthenticatedUser admin);

    AuditDeletion deletionOlderThan(int days);

    AuditDeletion deleteOlderThan(int days, AuthenticatedUser admin);

    List<AuditAdminEntry> adminEntries();
}
