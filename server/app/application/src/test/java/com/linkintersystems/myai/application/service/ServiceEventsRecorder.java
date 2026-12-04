package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import java.util.ArrayList;
import java.util.List;

public class ServiceEventsRecorder implements ServiceEvents {

    private final List<String> recorded = new ArrayList<>();

    @Override
    public synchronized void created(LlmService service) {
        record("created", service);
    }

    @Override
    public synchronized void changed(LlmService service) {
        record("changed", service);
    }

    @Override
    public synchronized void started(LlmService service) {
        record("started", service);
    }

    @Override
    public synchronized void stopped(LlmService service) {
        record("stopped", service);
    }

    @Override
    public synchronized void removed(LlmService service) {
        record("removed", service);
    }

    public synchronized List<String> recorded() {
        return List.copyOf(recorded);
    }

    private void record(String event, LlmService service) {
        recorded.add(event + " " + service.name().value());
    }
}
