package com.linkintersystems.myai.port.out.plugin;

public class PluginLoadingException extends RuntimeException {

    public PluginLoadingException(String message) {
        super(message);
    }

    public PluginLoadingException(String message, Throwable cause) {
        super(message, cause);
    }
}
