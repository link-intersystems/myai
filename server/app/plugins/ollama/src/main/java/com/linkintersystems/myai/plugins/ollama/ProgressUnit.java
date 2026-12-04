package com.linkintersystems.myai.plugins.ollama;

import java.util.Locale;

public enum ProgressUnit {

    BYTES {
        @Override
        String format(long completed, long total) {
            return String.format(Locale.ROOT, "%.1f / %.1f GB", completed / GIGABYTE, total / GIGABYTE);
        }
    },
    TENSORS {
        @Override
        String format(long completed, long total) {
            return completed + " / " + total + " tensors";
        }
    };

    private static final double GIGABYTE = 1024.0 * 1024 * 1024;

    abstract String format(long completed, long total);
}
