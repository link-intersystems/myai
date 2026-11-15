package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class StatListing {

    static final String FORMAT = "%F\t%s\t%Y\t%n\t%N";

    private static final String LINK_ARROW = " -> ";
    private static final int FIELDS = 5;

    List<ContainerFileEntry> entries(byte[] output) {
        Objects.requireNonNull(output, "output");
        return new String(output, StandardCharsets.UTF_8).lines()
                .map(this::entry)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<ContainerFileEntry> entry(String line) {
        String[] fields = line.split("\t", FIELDS);
        if (fields.length < FIELDS) {
            return Optional.empty();
        }
        try {
            ContainerFileKind kind = kindOf(fields[0]);
            String path = fields[3];
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (name.isEmpty()) {
                return Optional.empty();
            }
            long size = kind == ContainerFileKind.FILE ? Long.parseLong(fields[1]) : 0;
            Instant modified = Instant.ofEpochSecond(Long.parseLong(fields[2]));
            Optional<String> target = kind == ContainerFileKind.SYMLINK ? targetOf(fields[4]) : Optional.empty();
            return Optional.of(new ContainerFileEntry(name, kind, size, modified, target));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private ContainerFileKind kindOf(String type) {
        return switch (type) {
            case "directory" -> ContainerFileKind.DIRECTORY;
            case "regular file", "regular empty file" -> ContainerFileKind.FILE;
            case "symbolic link" -> ContainerFileKind.SYMLINK;
            default -> ContainerFileKind.OTHER;
        };
    }

    private Optional<String> targetOf(String quoted) {
        int arrow = quoted.indexOf(LINK_ARROW);
        return arrow < 0 ? Optional.empty() : Optional.of(unquoted(quoted.substring(arrow + LINK_ARROW.length())));
    }

    private String unquoted(String text) {
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            return text.substring(1, text.length() - 1);
        }
        if (text.length() >= 2 && text.startsWith("'") && text.endsWith("'")) {
            return text.substring(1, text.length() - 1).replace("'\\''", "'");
        }
        return text;
    }
}
