package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public final class JsonAuditRepositoryPortImplementor implements AuditRepositoryPort {

    private static final String SESSION_FILE = "session.json";

    private final OwnerOnlyDirectory audit;

    public JsonAuditRepositoryPortImplementor(Path dataDirectory) {
        this.audit = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("audit"));
    }

    @Override
    public List<AuditSession> sessions() {
        Path sessions = sessionsDirectory();
        if (!Files.isDirectory(sessions)) {
            return List.of();
        }
        try (Stream<Path> directories = Files.list(sessions)) {
            return directories.filter(Files::isDirectory)
                    .flatMap(directory -> sessionFile(directory).read().stream())
                    .map(new AuditSessionDocuments()::session)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list " + sessions, e);
        }
    }

    @Override
    public Optional<AuditSession> session(AuditSessionId id) {
        Objects.requireNonNull(id, "id");
        return sessionFile(directoryOf(id)).read().map(new AuditSessionDocuments()::session);
    }

    @Override
    public void save(AuditSession session) {
        Objects.requireNonNull(session, "session");
        audit.create();
        sessionFile(directoryOf(session.id())).write(new AuditSessionDocuments().document(session));
    }

    @Override
    public Optional<RecordedExchange> latestExchange(AuditSessionId id, int thread) {
        Objects.requireNonNull(id, "id");
        return exchangeFile(id, thread).read().map(new ExchangeDocuments()::exchange);
    }

    @Override
    public void saveLatestExchange(AuditSessionId id, int thread, RecordedExchange exchange) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(exchange, "exchange");
        audit.create();
        exchangeFile(id, thread).write(new ExchangeDocuments().document(exchange));
    }

    @Override
    public int deleteLastActiveBefore(Instant cutoff) {
        Objects.requireNonNull(cutoff, "cutoff");
        List<AuditSession> old = sessions().stream().filter(session -> session.lastActivity().isBefore(cutoff)).toList();
        old.forEach(session -> delete(directoryOf(session.id())));
        return old.size();
    }

    private Path sessionsDirectory() {
        return audit.resolve("sessions");
    }

    private Path directoryOf(AuditSessionId id) {
        return sessionsDirectory().resolve(id.value());
    }

    private JsonFile<AuditSessionDocument> sessionFile(Path directory) {
        return new JsonFile<>(directory.resolve(SESSION_FILE), new TypeReference<>() {
        }, audit.fileAttribute());
    }

    private JsonFile<ExchangeDocument> exchangeFile(AuditSessionId id, int thread) {
        return new JsonFile<>(directoryOf(id).resolve("thread-" + thread + ".json"), new TypeReference<>() {
        }, audit.fileAttribute());
    }

    private void delete(Path directory) {
        try (Stream<Path> files = Files.walk(directory)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + directory, e);
        }
    }
}
