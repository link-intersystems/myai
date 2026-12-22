package com.linkintersystems.myai.boot;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("myai.tls")
public record TlsProperties(@DefaultValue("true") boolean enabled, @DefaultValue("8443") int port, Path certificate,
        Path privateKey, @DefaultValue("ai.fritz.box") String commonName, @DefaultValue List<String> alternativeNames,
        @DefaultValue Redirect redirect) {

    public record Redirect(@DefaultValue("0") int port, Integer httpsPort) {
    }


    public TlsProperties {
        Objects.requireNonNull(commonName, "commonName");
        Objects.requireNonNull(alternativeNames, "alternativeNames");
        Objects.requireNonNull(redirect, "redirect");
        if ((certificate == null) != (privateKey == null)) {
            throw new IllegalArgumentException("Set both myai.tls.certificate and myai.tls.private-key, or neither");
        }
    }

    public int redirectHttpsPort() {
        return Optional.ofNullable(redirect.httpsPort()).orElse(port);
    }

    public Optional<Path> providedCertificate() {
        return Optional.ofNullable(certificate);
    }
}
