package com.linkintersystems.myai.adapter.web.certificate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public final class ProvidedServerCertificate implements ServerCertificate {

    private final CertificateFiles files;

    public ProvidedServerCertificate(CertificateFiles files) {
        this.files = Objects.requireNonNull(files, "files");
    }

    @Override
    public CertificateFiles files() {
        requireReadable(files.certificate());
        requireReadable(files.privateKey());
        return files;
    }

    private void requireReadable(Path file) {
        if (!Files.isReadable(file)) {
            throw new IllegalStateException("Cannot read the server certificate file " + file);
        }
    }
}
