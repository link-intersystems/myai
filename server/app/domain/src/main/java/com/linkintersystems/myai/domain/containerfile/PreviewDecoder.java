package com.linkintersystems.myai.domain.containerfile;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

public final class PreviewDecoder {

    private static final int MAX_CUT_BYTES = 3;

    public FilePreview preview(byte[] bytes, PreviewPart part, long totalSize) {
        Objects.requireNonNull(bytes, "bytes");
        Objects.requireNonNull(part, "part");
        if (totalSize == 0) {
            return new FilePreview.Empty();
        }
        boolean truncated = bytes.length < totalSize;
        byte[] whole = truncated ? withoutCutCharacter(bytes, part) : bytes;
        return text(whole)
                .<FilePreview>map(content -> new FilePreview.Text(content, part, totalSize, truncated))
                .orElse(new FilePreview.Binary(totalSize));
    }

    private byte[] withoutCutCharacter(byte[] bytes, PreviewPart part) {
        return part == PreviewPart.TAIL ? Arrays.copyOfRange(bytes, leadingContinuationBytes(bytes), bytes.length)
                : Arrays.copyOf(bytes, bytes.length - incompleteTrailingBytes(bytes));
    }

    private int leadingContinuationBytes(byte[] bytes) {
        int count = 0;
        while (count < MAX_CUT_BYTES && count < bytes.length && isContinuation(bytes[count])) {
            count++;
        }
        return count;
    }

    private int incompleteTrailingBytes(byte[] bytes) {
        for (int back = 1; back <= MAX_CUT_BYTES + 1 && back <= bytes.length; back++) {
            byte candidate = bytes[bytes.length - back];
            if (!isContinuation(candidate)) {
                return sequenceLength(candidate) > back ? back : 0;
            }
        }
        return 0;
    }

    private boolean isContinuation(byte value) {
        return (value & 0xC0) == 0x80;
    }

    private int sequenceLength(byte lead) {
        if ((lead & 0x80) == 0) {
            return 1;
        }
        if ((lead & 0xE0) == 0xC0) {
            return 2;
        }
        return (lead & 0xF0) == 0xE0 ? 3 : 4;
    }

    private Optional<String> text(byte[] bytes) {
        for (byte value : bytes) {
            if (value == 0) {
                return Optional.empty();
            }
        }
        try {
            return Optional.of(StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString());
        } catch (CharacterCodingException e) {
            return Optional.empty();
        }
    }
}
