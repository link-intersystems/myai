package com.linkintersystems.myai.adapter.registry;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record NextLink(Optional<String> header) {

    private static final Pattern NEXT = Pattern.compile("<([^>]+)>\\s*;\\s*rel=\"?next\"?");

    NextLink {
        Objects.requireNonNull(header, "header");
    }

    Optional<URI> resolvedAgainst(URI current) {
        return header.map(NEXT::matcher).filter(Matcher::find).map(next -> current.resolve(next.group(1)));
    }
}
