package com.linkintersystems.myai.port.out.service;

import java.nio.charset.StandardCharsets;

public class ServiceTokenKeyPortMock implements ServiceTokenKeyPort {

    @Override
    public byte[] key() {
        return "a fixed key for the service tokens in tests".getBytes(StandardCharsets.UTF_8);
    }
}
