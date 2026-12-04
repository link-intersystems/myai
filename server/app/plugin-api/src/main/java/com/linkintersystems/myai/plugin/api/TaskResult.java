package com.linkintersystems.myai.plugin.api;

public record TaskResult(int exitCode, boolean cancelled) {

    public boolean succeeded() {
        return !cancelled && exitCode == 0;
    }
}
