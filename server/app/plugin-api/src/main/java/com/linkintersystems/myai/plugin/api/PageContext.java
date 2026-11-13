package com.linkintersystems.myai.plugin.api;

import java.util.Map;

public interface PageContext {

    Html render(String template, Map<String, Object> variables);
}
