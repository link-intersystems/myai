package com.linkintersystems.myai.port.out.user;

import java.util.Optional;

public class InitialPasswordPortMock implements InitialPasswordPort {

    private String password;

    @Override
    public synchronized void publish(String published) {
        password = published;
    }

    @Override
    public synchronized void withdraw() {
        password = null;
    }

    public synchronized Optional<String> published() {
        return Optional.ofNullable(password);
    }
}
