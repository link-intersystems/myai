package com.linkintersystems.myai.port.in.user;

public interface ManageAccountPort {

    boolean hasApiToken(String name);

    void changePassword(String name, String current, String changed);

    String renewApiToken(String name);
}
