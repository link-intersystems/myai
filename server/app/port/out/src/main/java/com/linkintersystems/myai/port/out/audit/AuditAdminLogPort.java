package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import java.util.List;

public interface AuditAdminLogPort {

    void append(AuditAdminEntry entry);

    List<AuditAdminEntry> entries();
}
