package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class AuditAdminLogPortMock implements AuditAdminLogPort {

    private final List<AuditAdminEntry> entries = new CopyOnWriteArrayList<>();

    @Override
    public void append(AuditAdminEntry entry) {
        entries.add(entry);
    }

    @Override
    public List<AuditAdminEntry> entries() {
        return List.copyOf(entries);
    }
}
