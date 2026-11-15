package com.linkintersystems.myai.adapter.docker;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;

final class ContainerFilesFixture {

    static final Instant MODIFIED = Instant.parse("2026-11-14T09:41:00Z");
    static final long BIG_FILE_SIZE = 20L * 1024 * 1024;

    byte[] tar() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(bytes)) {
            tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);
            directory(tar, "data/");
            directory(tar, "data/logs/");
            file(tar, "data/logs/server.log", "line 1\nline 2\nlast line\n".getBytes(StandardCharsets.UTF_8));
            file(tar, "data/logs/empty.log", new byte[0]);
            file(tar, "data/big.bin", "a".repeat((int) BIG_FILE_SIZE - 1).concat("z").getBytes(StandardCharsets.UTF_8));
            TarArchiveEntry link = new TarArchiveEntry("data/current", TarArchiveEntry.LF_SYMLINK);
            link.setLinkName("logs");
            link.setModTime(MODIFIED.toEpochMilli());
            tar.putArchiveEntry(link);
            tar.closeArchiveEntry();
        }
        return bytes.toByteArray();
    }

    private void directory(TarArchiveOutputStream tar, String name) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setModTime(MODIFIED.toEpochMilli());
        tar.putArchiveEntry(entry);
        tar.closeArchiveEntry();
    }

    private void file(TarArchiveOutputStream tar, String name, byte[] content) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setSize(content.length);
        entry.setModTime(MODIFIED.toEpochMilli());
        tar.putArchiveEntry(entry);
        tar.write(content);
        tar.closeArchiveEntry();
    }
}
