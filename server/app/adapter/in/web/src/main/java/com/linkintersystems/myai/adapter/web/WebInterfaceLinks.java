package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import java.util.Objects;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public final class WebInterfaceLinks {

    private final WebInterfaceFramingPort framing;

    public WebInterfaceLinks(WebInterfaceFramingPort framing) {
        this.framing = Objects.requireNonNull(framing, "framing");
    }

    @ModelAttribute("webInterfaceQuery")
    public String query() {
        return framing.framed() ? "?embed=true" : "";
    }
}
