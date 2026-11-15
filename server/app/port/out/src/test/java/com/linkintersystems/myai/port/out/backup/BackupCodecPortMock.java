package com.linkintersystems.myai.port.out.backup;

import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.backup.UnreadableBackupException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class BackupCodecPortMock implements BackupCodecPort {

    private final Map<String, Backup> encoded = new HashMap<>();

    @Override
    public synchronized String encode(Backup backup) {
        String content = "backup-" + (encoded.size() + 1);
        encoded.put(content, backup);
        return content;
    }

    @Override
    public synchronized Backup decode(String content) {
        return Optional.ofNullable(encoded.get(content)).orElseThrow(() -> new UnreadableBackupException("Not a backup: " + content));
    }
}
