package com.linkintersystems.myai.port.in.service;

public interface LlmServiceSuspensionPort {

    LlmServiceRunReport resume();

    LlmServiceRunReport suspend();
}
