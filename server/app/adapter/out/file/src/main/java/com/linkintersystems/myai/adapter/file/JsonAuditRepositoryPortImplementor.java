package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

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
    public void delete(Collection<AuditSessionId> ids) {
        Objects.requireNonNull(ids, "ids").forEach(id -> delete(directoryOf(id)));
    }

    @Override
    public long storedBytes(AuditSessionId id) {
        return bytesBelow(directoryOf(Objects.requireNonNull(id, "id")));
    }

    private long bytesBelow(Path directory) {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(Files::isRegularFile).mapToLong(this::sizeOf).sum();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot measure " + directory, e);
        }
    }

    private long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }

    @Override
    public void export(Collection<AuditSessionId> ids, OutputStream out) throws IOException {
        Objects.requireNonNull(ids, "ids");
        Objects.requireNonNull(out, "out");
        ZipOutputStream zip = new ZipOutputStream(out);
        for (AuditSessionId id : ids) {
            addSession(zip, id);
        }
        zip.finish();
    }

    private void addSession(ZipOutputStream zip, AuditSessionId id) throws IOException {
        Path directory = directoryOf(id);
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".json")).sorted().toList()) {
                zip.putNextEntry(new ZipEntry(id.value() + "/" + file.getFileName()));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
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
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> files = Files.walk(directory)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + directory, e);
        }
    }
}
