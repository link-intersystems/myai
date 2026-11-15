package com.linkintersystems.myai.port.in.user;

public interface RouterAccessPort {

    boolean anonymousAllowed();

    void allowAnonymous(boolean allowed);
}
