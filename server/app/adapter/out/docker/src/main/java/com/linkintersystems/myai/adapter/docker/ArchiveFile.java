package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewDecoder;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.port.out.container.FileSink;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;

final class ArchiveFile {

    private final ArchiveResponse response;

    ArchiveFile(ArchiveResponse response) {
        this.response = Objects.requireNonNull(response, "response");
    }

    FilePreview preview(ReadBudget budget, PreviewPart part, int bytes) throws IOException {
        BudgetedStream stream = new BudgetedStream(response.tar(), budget);
        TarArchiveInputStream tar = new TarArchiveInputStream(stream);
        TarArchiveEntry entry = tar.getNextEntry();
        if (entry == null || !entry.isFile()) {
            return new FilePreview.Unreadable("Not a regular file");
        }
        long size = entry.getSize();
        byte[] head = tar.readNBytes((int) Math.min(bytes, size));
        if (part == PreviewPart.HEAD || head.length == size) {
            return new PreviewDecoder().preview(head, part, size);
        }
        try {
            return new PreviewDecoder().preview(tail(tar, head, bytes), PreviewPart.TAIL, size);
        } catch (IOException e) {
            if (stream.exhausted()) {
                return new PreviewDecoder().preview(head, PreviewPart.HEAD, size);
            }
            throw e;
        }
    }

    void copyTo(String fileName, FileSink sink) throws IOException {
        TarArchiveInputStream tar = new TarArchiveInputStream(response.tar());
        TarArchiveEntry entry = tar.getNextEntry();
        if (entry == null || !entry.isFile()) {
            throw new IOException(fileName + " is not a regular file");
        }
        try (OutputStream out = sink.open(fileName, entry.getSize())) {
            tar.transferTo(out);
        }
    }

    private byte[] tail(InputStream content, byte[] head, int bytes) throws IOException {
        TailBuffer tail = new TailBuffer(bytes);
        tail.append(head, head.length);
        byte[] chunk = new byte[64 * 1024];
        for (int count = content.read(chunk); count >= 0; count = content.read(chunk)) {
            tail.append(chunk, count);
        }
        return tail.bytes();
    }
}
