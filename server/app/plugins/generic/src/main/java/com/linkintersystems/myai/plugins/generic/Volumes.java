package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.ContainerVolume;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class Volumes {

    private static final String READ_ONLY = ":ro";

    private final String text;

    Volumes(String text) {
        this.text = Objects.requireNonNull(text, "text");
    }

    List<ContainerVolume> parse(List<String> errors) {
        List<ContainerVolume> volumes = new ArrayList<>();
        for (String line : new TextLines(text).lines()) {
            boolean readOnly = line.endsWith(READ_ONLY);
            String mount = readOnly ? line.substring(0, line.length() - READ_ONLY.length()) : line;
            int separator = mount.indexOf(':');
            try {
                if (separator < 0) {
                    throw new IllegalArgumentException("\"" + line + "\" is no name:/path");
                }
                volumes.add(new ContainerVolume(mount.substring(0, separator), mount.substring(separator + 1), readOnly));
            } catch (IllegalArgumentException e) {
                errors.add("Volumes: " + e.getMessage());
            }
        }
        return volumes;
    }
}
