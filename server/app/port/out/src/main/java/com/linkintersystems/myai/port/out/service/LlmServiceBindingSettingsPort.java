package com.linkintersystems.myai.port.out.service;

public interface LlmServiceBindingSettingsPort {

    boolean bound();

    void save(boolean bound);
}
