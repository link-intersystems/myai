package com.linkintersystems.myai.plugins.payloadbased;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PayloadBasedPluginComponentTest {

    private static final Map<String, String> ROUTES = Map.ofEntries(
            Map.entry("route-0-name", "fast"),
            Map.entry("route-0-criteria", "simple things"),
            Map.entry("route-0-service", "cpu"),
            Map.entry("route-0-model", "qwen3:4b"),
            Map.entry("route-1-name", "coding"),
            Map.entry("route-1-criteria", "code changes"),
            Map.entry("route-1-service", "gpu"),
            Map.entry("route-1-model", ""),
            Map.entry("classifier-service", "cpu"),
            Map.entry("classifier-model", "tev1:4b"),
            Map.entry("instructions", "Choose a route."),
            Map.entry("default-route", "coding"));

    private final RoutingStrategyType payloadBased = new PayloadBasedPlugin().routingStrategyTypes().getFirst();
    private final FakeServices services = new FakeServices();

    @BeforeEach
    void services() {
        services.add("cpu", "Ollama CPU", true, "tev1:4b");
        services.add("gpu", "Ollama GPU", true);
    }

    @Test
    void startsWithTheRoutesAndInstructionOfTheOldRouter() {
        assertThat(payloadBased.defaultSettings().get("routes")).hasValueSatisfying(routes -> assertThat(routes)
                .contains("\"fast\"").contains("\"coding\"").contains("\"reasoning\"").contains("\"large_context\""));
        assertThat(payloadBased.defaultSettings().get("default-route")).contains("coding");
    }

    @Test
    void asksTheRouterModelAndRoutesToTheChosenRoute() {
        services.answer("cpu", "/v1/systemone", "{\"answers\":{\"route\":{\"choice\":\"fast\",\"probabilities\":{\"fast\":0.9},\"confidence\":0.9}}}");

        RoutingDecision decision = decide(saved(ROUTES), RequestKind.MESSAGES, "rename this variable");

        assertThat(decision).isEqualTo(new RoutingDecision.RouteTo("cpu", "qwen3:4b"));
        assertThat(services.requests()).singleElement().asString().startsWith("cpu /v1/systemone ")
                .contains("\"model\":\"tev1:4b\"").contains("\"state\":\"rename this variable\"")
                .contains("\"instructions\":\"Choose a route.\"").contains("\"fast\":\"simple things\"").contains("\"coding\":\"code changes\"");
    }

    @Test
    void keepsTheRequestedModelForARouteWithoutModel() {
        services.answer("cpu", "/v1/systemone", "{\"answers\":{\"route\":{\"choice\":\"coding\"}}}");

        assertThat(decide(saved(ROUTES), RequestKind.CHAT_COMPLETIONS, "add a test"))
                .isEqualTo(new RoutingDecision.RouteTo("gpu", "requested"));
    }

    @Test
    void decidesTheEffortOfTheChosenRoute() {
        services.answer("cpu", "/v1/systemone", "{\"answers\":{\"route\":{\"choice\":\"fast\"}}}");
        Map<String, String> fields = new HashMap<>(ROUTES);
        fields.put("route-0-effort", "LOW");

        assertThat(decide(saved(fields), RequestKind.MESSAGES, "rename this variable"))
                .isEqualTo(new RoutingDecision.RouteTo("cpu", "qwen3:4b", Optional.of(Effort.LOW)));
    }

    @Test
    void rejectsUnknownEfforts() {
        Map<String, String> invalid = new HashMap<>(ROUTES);
        invalid.put("route-0-effort", "EXTREME");

        assertThat(payloadBased.settingsPage().submit(payloadBased.defaultSettings(), form(invalid), services))
                .isInstanceOf(SubmitResult.Invalid.class);
        assertThat(services.variables().get("errors")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(1);
    }

    @Test
    void usesTheDefaultRouteWithoutTextOrWhenTheRouterModelFails() {
        Settings settings = saved(ROUTES);

        assertThat(decide(settings, RequestKind.MESSAGES, "")).isEqualTo(new RoutingDecision.RouteTo("gpu", "requested"));
        assertThat(decide(settings, RequestKind.MESSAGES, "anything")).isEqualTo(new RoutingDecision.RouteTo("gpu", "requested"));
        services.answer("cpu", "/v1/systemone", "{\"answers\":{\"route\":{\"choice\":\"unknown\"}}}");
        assertThat(decide(settings, RequestKind.MESSAGES, "anything")).isEqualTo(new RoutingDecision.RouteTo("gpu", "requested"));
    }

    @Test
    void listsTheRouteNamesAndForwardsOtherPathsToTheDefaultRoute() {
        Settings settings = saved(ROUTES);

        assertThat(decide(settings, RequestKind.MODELS, "")).isEqualTo(new RoutingDecision.ListModels(List.of("fast", "coding")));
        assertThat(decide(settings, RequestKind.OTHER, "")).isEqualTo(new RoutingDecision.ForwardUnchanged("gpu", Optional.empty()));
    }

    @Test
    void testsAPromptWithTheSubmittedSettingsWithoutSaving() {
        services.answer("cpu", "/v1/systemone", "{\"answers\":{\"route\":{\"choice\":\"fast\",\"probabilities\":{\"fast\":0.8,\"coding\":0.2},\"confidence\":0.8}}}");
        Map<String, String> testing = new HashMap<>(ROUTES);
        testing.put("test", "on");
        testing.put("test-prompt", "fix a typo");

        SubmitResult result = payloadBased.settingsPage().submit(payloadBased.defaultSettings(), form(testing), services);

        assertThat(result).isInstanceOf(SubmitResult.Preview.class);
        assertThat(services.variables().get("test")).asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("route", "fast").containsEntry("probabilities", Map.of("fast", 0.8, "coding", 0.2));
    }

    @Test
    void validatesRoutesTheDefaultRouteAndTheRouterModel() {
        Map<String, String> invalid = new HashMap<>(ROUTES);
        invalid.put("default-route", "missing");
        invalid.put("classifier-service", "");
        invalid.put("route-1-criteria", "");

        assertThat(payloadBased.settingsPage().submit(payloadBased.defaultSettings(), form(invalid), services))
                .isInstanceOf(SubmitResult.Invalid.class);
        assertThat(services.variables().get("errors")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(3);
    }

    @Test
    void refersToTheServicesOfItsRoutesAndOfTheRouterModel() {
        Map<String, String> fields = new HashMap<>(ROUTES);
        fields.put("classifier-service", "router");
        fields.put("route-2-name", "unassigned");
        fields.put("route-2-criteria", "anything else");

        assertThat(((ReferencedServices) payloadBased).referencedServices(saved(fields))).containsExactlyInAnyOrder("cpu", "gpu", "router");
        assertThat(((ReferencedServices) payloadBased).referencedServices(payloadBased.defaultSettings())).isEmpty();
    }

    private Settings saved(Map<String, String> fields) {
        SubmitResult result = payloadBased.settingsPage().submit(payloadBased.defaultSettings(), form(fields), services);
        assertThat(result).isInstanceOf(SubmitResult.Saved.class);
        return ((SubmitResult.Saved) result).settings();
    }

    private RoutingDecision decide(Settings settings, RequestKind kind, String text) {
        return payloadBased.create(settings, services).decide(new InferenceRequest(kind, "/v1/x", Optional.of("requested"), text));
    }

    private FormData form(Map<String, String> fields) {
        Map<String, List<String>> form = new HashMap<>();
        fields.forEach((key, value) -> form.put(key, List.of(value)));
        return new FormData(form);
    }
}
