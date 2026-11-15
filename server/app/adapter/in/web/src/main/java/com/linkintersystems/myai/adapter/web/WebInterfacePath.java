package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.WebInterfaceName;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record WebInterfacePath(String path) {

    private static final Pattern SERVICE_SUB_PATH = Pattern.compile("/services/[^/]+/([^/]+)(/.*)?");

    WebInterfacePath {
        Objects.requireNonNull(path, "path");
    }

    boolean isWebInterface() {
        Matcher matcher = SERVICE_SUB_PATH.matcher(path);
        return matcher.matches() && isWebInterfaceName(matcher.group(1));
    }

    private boolean isWebInterfaceName(String segment) {
        try {
            new WebInterfaceName(segment);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
