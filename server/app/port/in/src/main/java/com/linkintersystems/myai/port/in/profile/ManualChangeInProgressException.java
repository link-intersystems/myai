package com.linkintersystems.myai.port.in.profile;

public final class ManualChangeInProgressException extends SwitchInProgressException {

    public ManualChangeInProgressException() {
        super("A manual change is in progress");
    }
}
