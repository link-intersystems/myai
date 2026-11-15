package com.linkintersystems.myai.port.out.backup;

import com.linkintersystems.myai.domain.backup.Backup;

public interface BackupCodecPort {

    String encode(Backup backup);

    Backup decode(String content);
}
