package com.linkintersystems.myai.adapter.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.backup.UnreadableBackupException;
import com.linkintersystems.myai.port.out.backup.BackupCodecPort;

public final class JacksonBackupCodecPortImplementor implements BackupCodecPort {

    private final ObjectMapper json = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @Override
    public String encode(Backup backup) {
        try {
            return json.writeValueAsString(new BackupDocument(backup));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot write the backup", e);
        }
    }

    @Override
    public Backup decode(String content) {
        try {
            return json.readValue(content, BackupDocument.class).toDomain();
        } catch (JsonProcessingException e) {
            throw new UnreadableBackupException(e.getOriginalMessage(), e);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new UnreadableBackupException(String.valueOf(e.getMessage()), e);
        }
    }
}
