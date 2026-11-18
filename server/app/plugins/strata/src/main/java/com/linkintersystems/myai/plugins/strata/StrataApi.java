package com.linkintersystems.myai.plugins.strata;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class StrataApi {

    private final ServiceConnection connection;
    private final ObjectMapper json = new ObjectMapper();

    StrataApi(ServiceConnection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    List<String> models() {
        HttpResult result = connection.get("/v1/models");
        if (!result.isSuccess()) {
            throw new IllegalStateException("Strata answered " + result.status() + ": " + result.body());
        }
        List<String> models = new ArrayList<>();
        read(result.body()).path("data").forEach(model -> models.add(model.path("id").asText()));
        return models;
    }

    Optional<Telemetry> telemetry() {
        HttpResult result = connection.get("/v1/telemetry");
        if (!result.isSuccess()) {
            return Optional.empty();
        }
        JsonNode body = read(result.body());
        if (!body.path("model").isObject()) {
            return Optional.empty();
        }
        return Optional.of(telemetryOf(body));
    }

    Optional<ExpertCache> expertCache() {
        HttpResult result = connection.get("/metrics");
        if (!result.isSuccess()) {
            return Optional.empty();
        }
        JsonNode engine = read(result.body()).path("engine");
        if (!engine.path("expert_slots").isNumber()) {
            return Optional.empty();
        }
        return Optional.of(new ExpertCache(engine.path("expert_slots").asLong(), engine.path("experts").asLong()));
    }

    private Telemetry telemetryOf(JsonNode body) {
        List<TelemetryDevice> devices = new ArrayList<>();
        for (JsonNode device : body.path("devices")) {
            devices.add(new TelemetryDevice(device.path("name").asText("GPU " + devices.size()),
                    device.path("mem_used").asLong(), device.path("mem_total").asLong(), device.path("util").asInt(),
                    device.path("temp").asDouble(), device.path("power").asDouble()));
        }
        JsonNode work = body.path("work");
        JsonNode last = body.path("recent").path(0);
        double decodeMs = last.path("decode_ms").asDouble();
        double lastTokensPerSecond = decodeMs > 0 ? last.path("output_tokens").asLong() * 1000.0 / decodeMs : 0;
        return new Telemetry(body.path("instance").path("state").asText("—"), body.path("model").path("id").asText(""),
                body.path("model").path("context").asLong(), work.path("active").asInt(),
                work.path("slots_effective").asInt(), work.path("queued").asInt(), lastTokensPerSecond,
                body.path("ram").path("used").asLong(), body.path("ram").path("total").asLong(),
                body.path("totals").path("requests").asLong(), body.path("totals").path("output_tokens").asLong(), devices);
    }

    private JsonNode read(String text) {
        try {
            return json.readTree(text);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Strata sent no JSON", e);
        }
    }
}
