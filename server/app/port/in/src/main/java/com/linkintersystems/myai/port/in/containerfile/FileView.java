package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import java.util.Objects;

public record FileView(ContainerPath path, FilePreview preview, PreviewPart requested) {

    public FileView {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(preview, "preview");
        Objects.requireNonNull(requested, "requested");
    }
}
