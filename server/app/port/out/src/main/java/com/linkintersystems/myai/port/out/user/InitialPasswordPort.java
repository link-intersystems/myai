package com.linkintersystems.myai.port.out.user;

public interface InitialPasswordPort {

    void publish(String password);

    void withdraw();
}
