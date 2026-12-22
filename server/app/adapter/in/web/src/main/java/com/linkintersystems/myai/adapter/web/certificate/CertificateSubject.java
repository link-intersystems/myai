package com.linkintersystems.myai.adapter.web.certificate;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record CertificateSubject(String commonName, List<String> alternativeNames) {

    public CertificateSubject {
        Objects.requireNonNull(commonName, "commonName");
        alternativeNames = List.copyOf(Objects.requireNonNull(alternativeNames, "alternativeNames"));
        new SubjectName(commonName);
        alternativeNames.forEach(SubjectName::new);
    }

    List<SubjectName> names() {
        return Stream.concat(Stream.of(commonName), alternativeNames.stream()).map(SubjectName::new).distinct().toList();
    }

    Set<String> normalizedNames() {
        return names().stream().map(SubjectName::normalized).collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
