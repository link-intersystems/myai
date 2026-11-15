package com.linkintersystems.myai.adapter.docker;

import java.util.Objects;

record ArchiveStat(String name, long size, long mode, String linkTarget) {

    private static final long DIRECTORY_BIT = 1L << 31;
    private static final long SYMLINK_BIT = 1L << 27;

    ArchiveStat {
        Objects.requireNonNull(name, "name");
        linkTarget = Objects.requireNonNullElse(linkTarget, "");
    }

    boolean isDirectory() {
        return (mode & DIRECTORY_BIT) != 0;
    }

    boolean isSymlink() {
        return (mode & SYMLINK_BIT) != 0;
    }
}
