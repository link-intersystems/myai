package com.linkintersystems.myai.port.out.template;

import java.util.Map;

public class TemplateRenderingPortMock implements TemplateRenderingPort {

    @Override
    public String render(String template, Map<String, Object> variables) {
        String rendered = template;
        for (Map.Entry<String, Object> variable : variables.entrySet()) {
            rendered = rendered.replace("${" + variable.getKey() + "}", String.valueOf(variable.getValue()));
        }
        return rendered;
    }
}
