package com.linkintersystems.myai.port.out.http;

import java.net.URI;
import java.util.HashSet;
import java.util.Set;

public class ServiceReadinessPortMock implements ServiceReadinessPort {

    private final Set<URI> silent = new HashSet<>();

    @Override
    public synchronized boolean answers(URI address) {
        return !silent.contains(address);
    }

    public synchronized void silence(URI address) {
        silent.add(address);
    }

    public synchronized void wakeUp(URI address) {
        silent.remove(address);
    }
}
