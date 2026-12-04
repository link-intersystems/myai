package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;

public interface ServiceEvents {

    void created(LlmService service);

    void changed(LlmService service);

    void started(LlmService service);

    void stopped(LlmService service);

    void removed(LlmService service);
}
