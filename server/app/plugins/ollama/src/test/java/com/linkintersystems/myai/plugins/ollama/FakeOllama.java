package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

final class FakeOllama implements ServiceConnection {

    private final Map<String, HttpResult> responses = new ConcurrentHashMap<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();

    @Override
    public HttpResult get(String path) {
        return answer("GET " + path, "");
    }

    @Override
    public HttpResult post(String path, String json) {
        return answer("POST " + path, json);
    }

    @Override
    public HttpResult delete(String path, String json) {
        return answer("DELETE " + path, json);
    }

    @Override
    public HttpResult postStreaming(String path, String json, Predicate<String> lines) {
        HttpResult result = answer("POST " + path, json);
        result.body().lines().takeWhile(lines).count();
        return result;
    }

    void respond(String request, String body) {
        respond(request, 200, body);
    }

    void respond(String request, int status, String body) {
        responses.put(request, new HttpResult(status, body));
    }

    List<String> requests() {
        return List.copyOf(requests);
    }

    private HttpResult answer(String request, String json) {
        requests.add((request + " " + json).strip());
        return responses.getOrDefault(request, new HttpResult(404, "not found"));
    }
}
