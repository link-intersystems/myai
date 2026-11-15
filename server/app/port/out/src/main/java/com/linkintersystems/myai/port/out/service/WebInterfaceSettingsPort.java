package com.linkintersystems.myai.port.out.service;

public interface WebInterfaceSettingsPort {

    boolean framed();

    void save(boolean framed);
}
