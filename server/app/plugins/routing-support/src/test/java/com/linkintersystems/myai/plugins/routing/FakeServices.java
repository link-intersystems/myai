package com.linkintersystems.myai.plugins.routing;

import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

public final class FakeServices implements PageContext, RoutingContext {

    private final List<RoutingTarget> services = new ArrayList<>();
    private final Map<String, List<String>> models = new HashMap<>();
    private final Map<String, String> answers = new HashMap<>();
    private final List<String> requests = new ArrayList<>();
    private Map<String, Object> variables = Map.of();

    public void add(String id, String name, boolean reachable, String... serviceModels) {
        services.add(new RoutingTarget(id, name, "fake", reachable));
        models.put(id, List.of(serviceModels));
    }

    public void answer(String service, String path, String body) {
        answers.put(service + " " + path, body);
    }

    public List<String> requests() {
        return List.copyOf(requests);
    }

    public Map<String, Object> variables() {
        return variables;
    }

    @Override
    public Html render(String template, Map<String, Object> variables) {
        this.variables = new TreeMap<>(variables);
        return new Html(template);
    }

    @Override
    public List<RoutingTarget> services() {
        return List.copyOf(services);
    }

    @Override
    public List<String> modelsOf(String service) {
        return models.getOrDefault(service, List.of());
    }

    @Override
    public Optional<ServiceConnection> connectionTo(String service) {
        return services.stream().filter(target -> target.id().equals(service) && target.reachable()).findFirst()
                .map(target -> connection(service));
    }

    private ServiceConnection connection(String service) {
        return new ServiceConnection() {
            @Override
            public HttpResult get(String path) {
                return respond(service, path, "");
            }

            @Override
            public HttpResult post(String path, String json) {
                return respond(service, path, json);
            }

            @Override
            public HttpResult delete(String path, String json) {
                return respond(service, path, json);
            }

            @Override
            public HttpResult postStreaming(String path, String json, Predicate<String> lines) {
                return respond(service, path, json);
            }
        };
    }

    private HttpResult respond(String service, String path, String json) {
        requests.add(service + " " + path + " " + json);
        String answer = answers.get(service + " " + path);
        return answer == null ? new HttpResult(500, "no answer") : new HttpResult(200, answer);
    }
}
