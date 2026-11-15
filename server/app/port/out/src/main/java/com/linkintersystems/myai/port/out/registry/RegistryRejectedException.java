package com.linkintersystems.myai.port.out.registry;

public final class RegistryRejectedException extends ImageRegistryException {

    private final int status;

    public RegistryRejectedException(String message, int status) {
        super(message, null);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
