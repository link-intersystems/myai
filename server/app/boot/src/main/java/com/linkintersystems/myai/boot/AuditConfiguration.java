package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonAuditAdminLogPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonAuditRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonAuditSettingsPortImplementor;
import com.linkintersystems.myai.application.audit.AdministerAuditLogPortImplementor;
import com.linkintersystems.myai.application.audit.AgentSupports;
import com.linkintersystems.myai.application.audit.AuditRecorder;
import com.linkintersystems.myai.application.audit.ListAuditSessionsPortImplementor;
import com.linkintersystems.myai.application.audit.ViewAuditSessionPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.audit.ViewAuditSessionPort;
import com.linkintersystems.myai.port.out.audit.AuditAdminLogPort;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPort;
import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AuditConfiguration {

    @Bean
    AuditSettingsPort auditSettingsPort(ServiceProperties properties) {
        return new JsonAuditSettingsPortImplementor(properties.dataDir());
    }

    @Bean
    AuditRepositoryPort auditRepositoryPort(ServiceProperties properties) {
        return new JsonAuditRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    AuditAdminLogPort auditAdminLogPort(ServiceProperties properties) {
        return new JsonAuditAdminLogPortImplementor(properties.dataDir());
    }

    @Bean
    AgentSupports agentSupports(PluginRegistry plugins) {
        return new AgentSupports(plugins);
    }

    @Bean(destroyMethod = "close")
    ExecutorService auditWriter() {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name("audit-writer").daemon().factory());
    }

    @Bean
    AuditRecorder auditRecorder(AuditSettingsPort settings, AuditRepositoryPort repository, AgentSupports agents,
            ExecutorService auditWriter) {
        return new AuditRecorder(settings, repository, agents, auditWriter);
    }

    @Bean
    ListAuditSessionsPort listAuditSessionsPort(AuditRepositoryPort repository, AgentSupports agents) {
        return new ListAuditSessionsPortImplementor(repository, agents, ZoneId.systemDefault());
    }

    @Bean
    ViewAuditSessionPort viewAuditSessionPort(AuditRepositoryPort repository, AgentSupports agents) {
        return new ViewAuditSessionPortImplementor(repository, agents);
    }

    @Bean
    AdministerAuditLogPort administerAuditLogPort(AuditSettingsPort settings, AuditRepositoryPort repository,
            AuditAdminLogPort adminLog) {
        return new AdministerAuditLogPortImplementor(settings, repository, adminLog, Clock.systemUTC());
    }
}
