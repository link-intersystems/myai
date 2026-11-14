package com.linkintersystems.myai.adapter.web;

import java.util.Locale;

record FileSize(long bytes) {

    private static final double KILOBYTE = 1024;

    String text() {
        if (bytes < KILOBYTE) {
            return bytes + " B";
        }
        if (bytes < KILOBYTE * KILOBYTE) {
            return Math.round(bytes / KILOBYTE) + " KB";
        }
        if (bytes < KILOBYTE * KILOBYTE * KILOBYTE) {
            return String.format(Locale.ROOT, "%.1f MB", bytes / KILOBYTE / KILOBYTE);
        }
        return String.format(Locale.ROOT, "%.1f GB", bytes / KILOBYTE / KILOBYTE / KILOBYTE);
    }
}
