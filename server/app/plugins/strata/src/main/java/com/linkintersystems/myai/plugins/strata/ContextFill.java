package com.linkintersystems.myai.plugins.strata;

public record ContextFill(long heldTokens, long capacity) {

    public String text() {
        return "context " + heldTokens + (capacity > 0 ? " / " + capacity + " (" + percent() + " %)" : "");
    }

    private long percent() {
        return Math.round(heldTokens * 100.0 / capacity);
    }
}
