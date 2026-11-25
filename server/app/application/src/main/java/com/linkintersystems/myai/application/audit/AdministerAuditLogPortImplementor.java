package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditAdminLogPort;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPort;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class AdministerAuditLogPortImplementor implements AdministerAuditLogPort {

    private final AuditSettingsPort settings;
    private final AuditRepositoryPort repository;
    private final AuditAdminLogPort adminLog;
    private final Clock clock;

    public AdministerAuditLogPortImplementor(AuditSettingsPort settings, AuditRepositoryPort repository,
            AuditAdminLogPort adminLog, Clock clock) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.adminLog = Objects.requireNonNull(adminLog, "adminLog");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public boolean enabled() {
        return settings.enabled();
    }

    @Override
    public synchronized void enable(boolean enabled, AuthenticatedUser admin) {
        requireAdmin(admin);
        if (settings.enabled() == enabled) {
            return;
        }
        settings.save(enabled);
        record(admin, enabled ? "switched the audit log on" : "switched the audit log off");
    }

    @Override
    public synchronized int delete(AuditSessionFilter filter, AuthenticatedUser admin) {
        requireAdmin(admin);
        List<AuditSessionId> selected = selected(filter, admin);
        repository.delete(selected);
        record(admin, "deleted " + selected.size() + " audit sessions" + filter.description());
        return selected.size();
    }

    @Override
    public void export(AuditSessionFilter filter, AuthenticatedUser admin, OutputStream out) throws IOException {
        requireAdmin(admin);
        Objects.requireNonNull(out, "out");
        List<AuditSessionId> selected = selected(filter, admin);
        repository.export(selected, out);
        record(admin, "exported " + selected.size() + " audit sessions" + filter.description());
    }

    @Override
    public List<AuditAdminEntry> adminEntries() {
        return adminLog.entries().stream().sorted(Comparator.comparing(AuditAdminEntry::at).reversed()).toList();
    }

    private List<AuditSessionId> selected(AuditSessionFilter filter, AuthenticatedUser admin) {
        return new AuditSessionSelection(repository, clock).select(admin, filter).stream().map(AuditSession::id).toList();
    }

    private void record(AuthenticatedUser admin, String action) {
        adminLog.append(new AuditAdminEntry(clock.instant(), admin.name(), action));
    }

    private void requireAdmin(AuthenticatedUser admin) {
        Objects.requireNonNull(admin, "admin");
        if (!admin.admin()) {
            throw new IllegalArgumentException(admin.name() + " is no admin");
        }
    }
}
