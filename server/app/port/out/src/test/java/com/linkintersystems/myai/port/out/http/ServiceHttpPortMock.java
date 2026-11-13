package com.linkintersystems.myai.port.out.http;

import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public class ServiceHttpPortMock implements ServiceHttpPort {

    private final Map<String, HttpResult> responses = new HashMap<>();
    private final List<String> requests = new ArrayList<>();

    @Override
    public synchronized HttpResult send(String method, URI uri, Optional<String> json) {
        requests.add(method + " " + uri + json.map(body -> " " + body).orElse(""));
        HttpResult response = responses.get(method + " " + uri);
        if (response == null) {
            throw new ServiceUnavailableException("No response for " + method + " " + uri, null);
        }
        return response;
    }

    @Override
    public HttpResult stream(URI uri, String json, Predicate<String> lines) {
        HttpResult response = send("POST", uri, Optional.of(json));
        response.body().lines().takeWhile(lines).count();
        return response;
    }

    public synchronized void respond(String method, String uri, int status, String body) {
        responses.put(method + " " + uri, new HttpResult(status, body));
    }

    public synchronized List<String> requests() {
        return List.copyOf(requests);
    }
}
