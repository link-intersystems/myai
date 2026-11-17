package com.linkintersystems.myai.plugins.passthrough;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugins.routing.FakeServices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PassthroughPluginComponentTest {

    private final RoutingStrategyType passthrough = new PassthroughPlugin().routingStrategyTypes().getFirst();
    private final FakeServices services = new FakeServices();

    @Test
    void forwardsEveryRequestIncludingModelListsUnchangedToTheService() {
        Settings settings = passthrough.defaultSettings().with("service", "s1");

        assertThat(decide(settings, RequestKind.MODELS)).isEqualTo(new RoutingDecision.ForwardUnchanged("s1", Optional.empty()));
        assertThat(decide(settings, RequestKind.OTHER)).isEqualTo(new RoutingDecision.ForwardUnchanged("s1", Optional.empty()));
    }

    @Test
    void replacesTheModelWhenOneIsSet() {
        assertThat(decide(passthrough.defaultSettings().with("service", "s1").with("model", "qwen3"), RequestKind.MESSAGES))
                .isEqualTo(new RoutingDecision.ForwardUnchanged("s1", Optional.of("qwen3")));
    }

    @Test
    void rejectsRequestsUntilAServiceIsChosen() {
        assertThat(decide(passthrough.defaultSettings(), RequestKind.MESSAGES)).isInstanceOf(RoutingDecision.Reject.class);
    }

    @Test
    void offersTheServicesAndTheChosenServicesModelsAndRequiresAnExistingService() {
        services.add("s1", "Strata", true, "qwen3.8");

        passthrough.settingsPage().render(passthrough.defaultSettings().with("service", "s1"), services);
        assertThat(services.variables()).containsEntry("models", List.of("qwen3.8")).containsEntry("broken", false);

        assertThat(passthrough.settingsPage().submit(passthrough.defaultSettings(), form("gone"), services))
                .isInstanceOf(SubmitResult.Invalid.class);
        assertThat(passthrough.settingsPage().submit(passthrough.defaultSettings(), form("s1"), services))
                .isInstanceOf(SubmitResult.Saved.class);
    }

    @Test
    void showsAServiceThatNoLongerExists() {
        passthrough.settingsPage().render(passthrough.defaultSettings().with("service", "gone"), services);

        assertThat(services.variables()).containsEntry("broken", true);
    }

    @Test
    void refersToItsServiceOnceOneIsChosen() {
        ReferencedServices references = (ReferencedServices) passthrough;

        assertThat(references.referencedServices(passthrough.defaultSettings().with("service", "s1"))).containsExactly("s1");
        assertThat(references.referencedServices(passthrough.defaultSettings())).isEmpty();
    }

    private RoutingDecision decide(Settings settings, RequestKind kind) {
        return passthrough.create(settings, services).decide(new InferenceRequest(kind, "/v1/x", Optional.of("m"), ""));
    }

    private FormData form(String service) {
        return new FormData(Map.of("service", List.of(service), "model", List.of("")));
    }
}
