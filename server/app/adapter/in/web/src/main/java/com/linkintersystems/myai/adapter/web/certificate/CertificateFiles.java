package com.linkintersystems.myai.adapter.web.certificate;

import java.nio.file.Path;
import java.util.Objects;

public record CertificateFiles(Path certificate, Path privateKey) {

    public CertificateFiles {
        Objects.requireNonNull(certificate, "certificate");
        Objects.requireNonNull(privateKey, "privateKey");
    }
}
