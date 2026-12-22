package com.linkintersystems.myai.adapter.web.certificate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

final class CurrentCertificate {

    private static final int DNS_NAME = 2;
    private static final int IP_ADDRESS = 7;

    private final CertificateFiles files;

    CurrentCertificate(CertificateFiles files) {
        this.files = Objects.requireNonNull(files, "files");
    }

    boolean serves(CertificateSubject subject, Instant validUntil) {
        if (!Files.isRegularFile(files.certificate()) || !Files.isRegularFile(files.privateKey())) {
            return false;
        }
        try {
            X509Certificate certificate = read();
            return certificate.getNotAfter().toInstant().isAfter(validUntil) && names(certificate).equals(subject.normalizedNames());
        } catch (IOException | GeneralSecurityException | RuntimeException unreadable) {
            return false;
        }
    }

    private X509Certificate read() throws IOException, GeneralSecurityException {
        try (InputStream in = Files.newInputStream(files.certificate())) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
    }

    private Set<String> names(X509Certificate certificate) throws GeneralSecurityException {
        Collection<List<?>> alternativeNames = certificate.getSubjectAlternativeNames();
        Set<String> names = new LinkedHashSet<>();
        if (alternativeNames != null) {
            alternativeNames.stream()
                    .filter(name -> name.get(0) instanceof Integer type && (type == DNS_NAME || type == IP_ADDRESS))
                    .map(name -> new SubjectName(String.valueOf(name.get(1))).normalized())
                    .forEach(names::add);
        }
        return names;
    }
}
