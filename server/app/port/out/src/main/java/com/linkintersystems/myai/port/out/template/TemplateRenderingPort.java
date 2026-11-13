package com.linkintersystems.myai.port.out.template;

import java.util.Map;

public interface TemplateRenderingPort {

    String render(String template, Map<String, Object> variables);
}
