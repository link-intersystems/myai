package com.linkintersystems.myai.adapter.registry;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record BearerChallenge(String header) {

    private static final String SCHEME = "bearer ";
    private static final Pattern PARAMETER = Pattern.compile("(\\w+)=\"([^\"]*)\"");

    BearerChallenge {
        Objects.requireNonNull(header, "header");
    }

    boolean isBearer() {
        return header.regionMatches(true, 0, SCHEME, 0, SCHEME.length()) && parameters().containsKey("realm");
    }

    URI tokenAddress() {
        Map<String, String> parameters = parameters();
        StringBuilder address = new StringBuilder(parameters.get("realm"));
        String separator = address.indexOf("?") < 0 ? "?" : "&";
        for (String name : new String[] {"service", "scope"}) {
            Optional<String> value = Optional.ofNullable(parameters.get(name));
            if (value.isPresent()) {
                address.append(separator).append(name).append('=').append(URLEncoder.encode(value.get(), StandardCharsets.UTF_8));
                separator = "&";
            }
        }
        return URI.create(address.toString());
    }

    private Map<String, String> parameters() {
        Map<String, String> parameters = new LinkedHashMap<>();
        Matcher parameter = PARAMETER.matcher(header);
        while (parameter.find()) {
            parameters.put(parameter.group(1).toLowerCase(), parameter.group(2));
        }
        return parameters;
    }
}
