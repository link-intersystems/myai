package com.linkintersystems.myai.adapter.file;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.AuditThread;
import com.linkintersystems.myai.domain.audit.AuditedRequest;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.domain.audit.RequestOutcome;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonAuditStoresSemiIntegrationTest {

    private static final Instant START = Instant.parse("2026-11-25T10:00:00Z");

    @TempDir
    private Path data;

    @Test
    void storesSessionsAndTheirLatestExchangesOwnerOnly() throws IOException {
        JsonAuditRepositoryPortImplementor repository = new JsonAuditRepositoryPortImplementor(data);
        AuditSession session = session("claude-code-1", START);
        byte[] binary = {(byte) 0xff, 0x00, 0x10};
        RecordedExchange exchange = new RecordedExchange("/v1/messages", Map.of("x-session", "s"),
                "{\"messages\":[]}".getBytes(StandardCharsets.UTF_8), 200, Map.of("Content-Type", "text/event-stream"), binary);

        repository.saveLatestExchange(session.id(), 1, exchange);
        repository.save(session);

        assertThat(repository.session(session.id())).hasValue(session);
        assertThat(repository.sessions()).containsExactly(session);
        long sessionBytes = Files.size(data.resolve("audit/sessions/claude-code-1/session.json"))
                + Files.size(data.resolve("audit/sessions/claude-code-1/thread-1.json"));
        assertThat(repository.storedBytes(session.id())).isEqualTo(sessionBytes);
        RecordedExchange reloaded = repository.latestExchange(session.id(), 1).orElseThrow();
        assertThat(reloaded.requestBody()).isEqualTo(exchange.requestBody());
        assertThat(reloaded.responseBody()).isEqualTo(binary);
        assertThat(reloaded.requestHeaders()).isEqualTo(exchange.requestHeaders());
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(data.resolve("audit")))).isEqualTo("rwx------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(
                data.resolve("audit/sessions/claude-code-1/thread-1.json")))).isEqualTo("rw-------");
    }

    @Test
    void deletesAndExportsTheGivenSessions() throws IOException {
        JsonAuditRepositoryPortImplementor repository = new JsonAuditRepositoryPortImplementor(data);
        repository.save(session("old-1", START));
        repository.saveLatestExchange(new AuditSessionId("old-1"), 1, new RecordedExchange("/v1/messages", Map.of(),
                new byte[0], 200, Map.of(), new byte[0]));
        repository.save(session("new-1", START.plus(Duration.ofDays(2))));
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        repository.export(List.of(new AuditSessionId("old-1")), out);
        repository.delete(List.of(new AuditSessionId("old-1"), new AuditSessionId("gone-1")));

        assertThat(entriesOf(out.toByteArray())).containsExactly("old-1/session.json", "old-1/thread-1.json");
        assertThat(repository.sessions()).extracting(stored -> stored.id().value()).containsExactly("new-1");
        assertThat(data.resolve("audit/sessions/old-1")).doesNotExist();
    }

    private List<String> entriesOf(byte[] zip) throws IOException {
        List<String> names = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    @Test
    void storesSettingsOffByDefaultAndAppendsAdminEntries() {
        JsonAuditSettingsPortImplementor settings = new JsonAuditSettingsPortImplementor(data);
        JsonAuditAdminLogPortImplementor log = new JsonAuditAdminLogPortImplementor(data);

        assertThat(settings.enabled()).isFalse();
        settings.save(true);
        log.append(new AuditAdminEntry(START, "admin", "switched the audit log on"));
        log.append(new AuditAdminEntry(START.plusSeconds(1), "admin", "switched the audit log off"));

        assertThat(new JsonAuditSettingsPortImplementor(data).enabled()).isTrue();
        assertThat(new JsonAuditAdminLogPortImplementor(data).entries()).extracting(AuditAdminEntry::action)
                .containsExactly("switched the audit log on", "switched the audit log off");
    }

    private AuditSession session(String id, Instant at) {
        AuditSession empty = new AuditSession(new AuditSessionId(id), "claude-code", Optional.of("s"),
                new AuditCaller(AuditCaller.Kind.USER, "alice"), at);
        AuditThread thread = empty.newThread(Optional.empty());
        return empty.with(thread, new AuditedRequest(at, Duration.ofMillis(12), 200, RequestOutcome.COMPLETED, 1,
                "/v1/messages", Optional.of("Main"), Optional.empty(), Optional.of("qwen")));
    }
}
