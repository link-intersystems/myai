package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.plugin.api.Message;
import java.util.List;
import java.util.Map;

interface ApiFormat {

    boolean handles(String path);

    List<Message> requestMessages(JsonNode request);

    List<Message> answer(JsonNode response);

    List<Message> streamedAnswer(List<SseEvent> events);

    Map<String, String> usage(JsonNode response);

    Map<String, String> streamedUsage(List<SseEvent> events);
}
