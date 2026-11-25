package com.linkintersystems.myai.port.in.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public interface AdministerAuditLogPort {

    boolean enabled();

    void enable(boolean enabled, AuthenticatedUser admin);

    int delete(AuditSessionFilter filter, AuthenticatedUser admin);

    void export(AuditSessionFilter filter, AuthenticatedUser admin, OutputStream out) throws IOException;

    List<AuditAdminEntry> adminEntries();
}
