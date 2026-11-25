package com.linkintersystems.myai.port.in.image;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public class ImageVersionsUnavailableException extends RuntimeException {

    public ImageVersionsUnavailableException(LlmServiceId service) {
        super("Service " + service.value() + " has no image versions to browse");
    }
}
