package com.linkintersystems.myai.domain.containerfile;

import java.util.Objects;

public sealed interface FilePreview {

    record Text(String content, PreviewPart part, long totalSize, boolean truncated) implements FilePreview {

        public Text {
            Objects.requireNonNull(content, "content");
            Objects.requireNonNull(part, "part");
        }
    }

    record Binary(long size) implements FilePreview {
    }

    record Empty() implements FilePreview {
    }

    record Unreadable(String reason) implements FilePreview {

        public Unreadable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
