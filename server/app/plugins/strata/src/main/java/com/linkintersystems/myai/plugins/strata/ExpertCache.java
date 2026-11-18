package com.linkintersystems.myai.plugins.strata;

public record ExpertCache(long inVram, long total) {

    public String text() {
        return "Experts in VRAM " + inVram + (total > 0 ? " / " + total : "");
    }
}
