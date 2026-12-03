package com.linkintersystems.myai.plugins.modelbased;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugins.routing.FakeServices;
import com.linkintersystems.myai.plugins.routing.RouteRow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

class ModelBasedPluginComponentTest {

    private final RoutingStrategyType modelBased = new ModelBasedPlugin().routingStrategyTypes().getFirst();
    private final FakeServices services = new FakeServices();

    @Test
    void routesTheRequestedModelNameToItsRouteAndAnyOtherToTheDefault() {
        Settings settings = saved(Map.of("route-0-name", "coding", "route-0-service", "gpu", "route-0-model", "qwen3-coder:30b",
                "route-1-name", "fast", "route-1-service", "cpu", "route-1-model", "",
                "default-service", "strata", "default-model", "qwen3.8"));

        assertThat(decide(settings, RequestKind.MESSAGES, "coding")).isEqualTo(new RoutingDecision.RouteTo("gpu", "qwen3-coder:30b"));
        assertThat(decide(settings, RequestKind.CHAT_COMPLETIONS, "fast")).isEqualTo(new RoutingDecision.RouteTo("cpu", "fast"));
        assertThat(decide(settings, RequestKind.MESSAGES, "claude-opus-5-5")).isEqualTo(new RoutingDecision.RouteTo("strata", "qwen3.8"));
        assertThat(decide(settings, RequestKind.MODELS, "")).isEqualTo(new RoutingDecision.ListModels(List.of("coding", "fast")));
        assertThat(decide(settings, RequestKind.OTHER, "")).isEqualTo(new RoutingDecision.ForwardUnchanged("strata", Optional.empty()));
    }

    @Test
    void decidesTheEffortOfTheChosenRouteOrOfTheDefaultRoute() {
        Settings settings = saved(Map.of("route-0-name", "coding", "route-0-service", "gpu", "route-0-effort", "HIGH",
                "route-1-name", "fast", "route-1-service", "cpu", "default-service", "strata", "default-effort", "LOW"));

        assertThat(decide(settings, RequestKind.MESSAGES, "coding"))
                .isEqualTo(new RoutingDecision.RouteTo("gpu", "coding", Optional.of(Effort.HIGH)));
        assertThat(decide(settings, RequestKind.MESSAGES, "fast")).isEqualTo(new RoutingDecision.RouteTo("cpu", "fast", Optional.empty()));
        assertThat(decide(settings, RequestKind.MESSAGES, "other"))
                .isEqualTo(new RoutingDecision.RouteTo("strata", "other", Optional.of(Effort.LOW)));
    }

    @Test
    void rejectsUnknownEfforts() {
        SubmitResult result = modelBased.settingsPage().submit(modelBased.defaultSettings(),
                form(Map.of("route-0-name", "coding", "route-0-service", "gpu", "route-0-effort", "EXTREME",
                        "default-service", "gpu", "default-effort", "EXTREME")), services);

        assertThat(result).isInstanceOf(SubmitResult.Invalid.class);
        assertThat(services.variables().get("errors")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(2);
    }

    @Test
    void rejectsUnknownModelsWithoutADefaultRoute() {
        Settings settings = saved(Map.of("route-0-name", "coding", "route-0-service", "gpu"));

        assertThat(decide(settings, RequestKind.MESSAGES, "other")).isInstanceOfSatisfying(RoutingDecision.Reject.class,
                reject -> assertThat(reject.status()).isEqualTo(400));
    }

    @Test
    void validatesNamesAndServices() {
        SubmitResult result = modelBased.settingsPage().submit(modelBased.defaultSettings(),
                form(Map.of("route-0-name", "has space", "route-0-service", "gpu", "route-1-name", "x", "route-2-name", "x",
                        "route-2-service", "gpu")), services);

        assertThat(result).isInstanceOf(SubmitResult.Invalid.class);
        assertThat(services.variables().get("errors")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(3);
    }

    @Test
    void showsRoutesToDeletedServicesAsBroken() {
        services.add("gpu", "Ollama GPU", true, "qwen3");
        Settings settings = saved(Map.of("route-0-name", "coding", "route-0-service", "gone", "route-1-name", "fast",
                "route-1-service", "gpu", "default-service", "gone"));

        modelBased.settingsPage().render(settings, services);

        assertThat(services.variables().get("routes")).asInstanceOf(InstanceOfAssertFactories.list(RouteRow.class))
                .extracting(RouteRow::brokenService).containsExactly(true, false, false);
        assertThat(services.variables()).containsEntry("defaultBroken", true).containsEntry("models", Map.of("gpu", List.of("qwen3")));
    }

    @Test
    void refersToTheServicesOfItsRoutesAndOfTheDefaultRoute() {
        Settings settings = saved(Map.of("route-0-name", "coding", "route-0-service", "gpu", "route-0-model", "",
                "route-1-name", "fast", "route-1-service", "gpu", "route-1-model", "", "default-service", "strata"));

        assertThat(((ReferencedServices) modelBased).referencedServices(settings)).containsExactlyInAnyOrder("gpu", "strata");
        assertThat(((ReferencedServices) modelBased).referencedServices(modelBased.defaultSettings())).isEmpty();
    }

    private Settings saved(Map<String, String> fields) {
        SubmitResult result = modelBased.settingsPage().submit(modelBased.defaultSettings(), form(fields), services);
        assertThat(result).isInstanceOf(SubmitResult.Saved.class);
        return ((SubmitResult.Saved) result).settings();
    }

    private RoutingDecision decide(Settings settings, RequestKind kind, String model) {
        return modelBased.create(settings, services)
                .decide(new InferenceRequest(kind, "/v1/x", model.isEmpty() ? Optional.empty() : Optional.of(model), ""));
    }

    private FormData form(Map<String, String> fields) {
        Map<String, List<String>> form = new HashMap<>();
        fields.forEach((key, value) -> form.put(key, List.of(value)));
        return new FormData(form);
    }
}
