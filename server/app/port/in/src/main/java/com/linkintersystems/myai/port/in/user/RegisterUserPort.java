package com.linkintersystems.myai.port.in.user;

public interface RegisterUserPort {

    boolean isOpen();

    RegistrationOutcome register(String name, String password);
}
