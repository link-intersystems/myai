package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface ServiceStateChanges {

    ServiceStateChanges NONE = new ServiceStateChanges() {
    };

    default void changing(LlmServiceId service) {
    }

    default void changed(LlmServiceId service) {
    }

    default void removing(LlmServiceId service) {
    }
}
