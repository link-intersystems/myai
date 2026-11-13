package com.linkintersystems.myai.plugins.openaicompatible;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.Set;

final class EndpointUrl {

    private static final Set<String> SCHEMES = Set.of("http", "https");

    Optional<URI> parse(String text) {
        try {
            URI uri = new URI(text.strip());
            boolean valid = uri.getScheme() != null && SCHEMES.contains(uri.getScheme().toLowerCase())
                    && uri.getHost() != null && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                    && uri.getRawFragment() == null;
            return valid ? Optional.of(withoutTrailingSlash(uri)) : Optional.empty();
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    private URI withoutTrailingSlash(URI uri) {
        String text = uri.toString();
        return text.endsWith("/") ? URI.create(text.substring(0, text.length() - 1)) : uri;
    }
}
