package com.linkintersystems.myai.port.out.registry;

public abstract sealed class ImageRegistryException extends RuntimeException
        permits RegistryUnreachableException, RegistryTimeoutException, RegistryRateLimitedException, RegistryRejectedException,
        RegistryLoginRejectedException {

    protected ImageRegistryException(String message, Throwable cause) {
        super(message, cause);
    }
}
