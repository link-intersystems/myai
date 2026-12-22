package com.linkintersystems.myai.adapter.web.certificate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

public final class GeneratedServerCertificate implements ServerCertificate {

    private static final Duration RENEWAL = Duration.ofDays(30);

    private final Path directory;
    private final CertificateSubject subject;
    private final Clock clock;

    public GeneratedServerCertificate(Path directory, CertificateSubject subject, Clock clock) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.subject = Objects.requireNonNull(subject, "subject");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public synchronized CertificateFiles files() {
        CertificateFiles files = new CertificateFiles(directory.resolve("server.crt"), directory.resolve("server.key"));
        if (!new CurrentCertificate(files).serves(subject, clock.instant().plus(RENEWAL))) {
            generate(files);
        }
        return files;
    }

    private void generate(CertificateFiles files) {
        try {
            new SelfSignedCertificate(subject, clock).writeTo(files, new OwnerOnlyFiles(directory));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the server certificate to " + directory, e);
        }
    }
}
