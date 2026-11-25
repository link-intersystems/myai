package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.audit.AuditAdminEntry;
import com.linkintersystems.myai.port.out.audit.AuditAdminLogPort;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class JsonAuditAdminLogPortImplementor implements AuditAdminLogPort {

    private final OwnerOnlyDirectory audit;

    public JsonAuditAdminLogPortImplementor(Path dataDirectory) {
        this.audit = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("audit"));
    }

    @Override
    public synchronized void append(AuditAdminEntry entry) {
        Objects.requireNonNull(entry, "entry");
        List<EntryDocument> entries = new ArrayList<>(file().read().orElse(List.of()));
        entries.add(new EntryDocument(entry.at().toString(), entry.admin(), entry.action()));
        audit.create();
        file().write(entries);
    }

    @Override
    public synchronized List<AuditAdminEntry> entries() {
        return file().read().orElse(List.of()).stream()
                .map(entry -> new AuditAdminEntry(Instant.parse(entry.at()), entry.admin(), entry.action()))
                .toList();
    }

    private JsonFile<List<EntryDocument>> file() {
        return new JsonFile<>(audit.resolve("admin-entries.json"), new TypeReference<>() {
        }, audit.fileAttribute());
    }

    record EntryDocument(String at, String admin, String action) {
    }
}
