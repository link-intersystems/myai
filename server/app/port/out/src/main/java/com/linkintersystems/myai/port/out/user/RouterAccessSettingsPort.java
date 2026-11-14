package com.linkintersystems.myai.port.out.user;

public interface RouterAccessSettingsPort {

    boolean anonymousAllowed();

    void save(boolean anonymousAllowed);
}
