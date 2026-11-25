package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.AuditDeletion;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditAdminLogPort;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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
        adminLog.append(new AuditAdminEntry(clock.instant(), admin.name(),
                enabled ? "switched the audit log on" : "switched the audit log off"));
    }

    @Override
    public AuditDeletion deletionOlderThan(int days) {
        Instant cutoff = cutoff(days);
        int sessions = (int) repository.sessions().stream().map(AuditSession::lastActivity)
                .filter(lastActivity -> lastActivity.isBefore(cutoff)).count();
        return new AuditDeletion(cutoff, sessions);
    }

    @Override
    public synchronized AuditDeletion deleteOlderThan(int days, AuthenticatedUser admin) {
        requireAdmin(admin);
        Instant cutoff = cutoff(days);
        int deleted = repository.deleteLastActiveBefore(cutoff);
        adminLog.append(new AuditAdminEntry(clock.instant(), admin.name(),
                "deleted " + deleted + " audit sessions last active before " + cutoff));
        return new AuditDeletion(cutoff, deleted);
    }

    @Override
    public List<AuditAdminEntry> adminEntries() {
        return adminLog.entries().stream().sorted(Comparator.comparing(AuditAdminEntry::at).reversed()).toList();
    }

    private Instant cutoff(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("The number of days must not be negative: " + days);
        }
        return clock.instant().minus(Duration.ofDays(days));
    }

    private void requireAdmin(AuthenticatedUser admin) {
        Objects.requireNonNull(admin, "admin");
        if (!admin.admin()) {
            throw new IllegalArgumentException(admin.name() + " is no admin");
        }
    }
}
