package com.linkintersystems.myai.plugins.generic;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class GenericPluginComponentTest {

    private final LlmServiceType type = new GenericPlugin().llmServiceTypes().getFirst();

    @Test
    void runsTheChosenImageWithItsArgumentsEnvironmentSecretsVolumesAndDevices() {
        Settings saved = saved(form());
        LlmDevice gpu = new LlmDevice("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU, "R9700", List.of("/dev/dri/renderD128"), false,
                Optional.of(0));

        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(
                new LlmServiceConfig("s1", "vLLM", saved.withSecret("env:HF_TOKEN", new Secret("hf-123")), List.of(gpu)));

        assertThat(spec.image()).isEqualTo("vllm/vllm-openai:v0.11.0");
        assertThat(spec.apiPort()).isEqualTo(8000);
        assertThat(spec.entrypoint()).isEmpty();
        assertThat(spec.command()).containsExactly("--model", "Qwen/Qwen3-8B");
        assertThat(spec.environment()).containsEntry("VLLM_LOGGING", "debug=1").containsEntry("HF_TOKEN", "hf-123");
        assertThat(spec.volumes()).containsExactly(new ContainerVolume("hf-cache", "/root/.cache/huggingface", false),
                new ContainerVolume("config", "/config", true));
        assertThat(spec.deviceNodes()).containsExactly("/dev/dri/renderD128");
    }

    @Test
    void speaksTheChosenLlmApisAndExportsTheDeclaredWebInterfaces() {
        LlmServiceConfig config = config(saved(form()));

        assertThat(type.apis(config)).containsExactly(ApiFlavor.OPENAI);
        assertThat(((WebInterfaces) type).webInterfaces(config)).containsExactly(
                new WebInterfaceDefinition("docs", "API docs", "/docs", Optional.empty(), true),
                new WebInterfaceDefinition("metrics", "Metrics", "/", Optional.of(9100), true));
    }

    @Test
    void servesOnlyWebInterfacesWhenNoLlmApiIsChosen() {
        Map<String, List<String>> fields = form();
        fields.remove("apis");
        LlmServiceConfig config = config(saved(fields));

        assertThat(type.apis(config)).isEmpty();
        assertThat(type.availableModels(config, new Models("{\"data\":[{\"id\":\"x\"}]}"))).isEmpty();
    }

    @Test
    void listsTheModelsOfItsLlmApi() {
        assertThat(type.availableModels(config(saved(form())), new Models("{\"data\":[{\"id\":\"Qwen/Qwen3-8B\"}]}")))
                .containsExactly("Qwen/Qwen3-8B");
    }

    @Test
    void keepsAStoredSecretWhoseNameStaysAndDeletesOneThatIsRemoved() {
        Settings stored = Settings.EMPTY.withSecret("env:HF_TOKEN", Secret.REDACTED).withSecret("env:OLD", Secret.REDACTED);
        Map<String, List<String>> fields = form();
        fields.put("secret-environment", List.of("HF_TOKEN\nAPI_KEY=k-1"));

        Settings saved = saved(stored, fields);

        assertThat(saved.secrets()).containsOnlyKeys("env:HF_TOKEN", "env:API_KEY").containsEntry("env:HF_TOKEN", Secret.REDACTED)
                .containsEntry("env:API_KEY", new Secret("k-1"));
    }

    @Test
    void rejectsMalformedLinesAndANameThatIsBothPlainAndSecret() {
        Map<String, List<String>> fields = form();
        fields.put("environment", List.of("not a variable\nHF_TOKEN=plain"));
        fields.put("secret-environment", List.of("HF_TOKEN=s\nUNSET"));
        fields.put("volumes", List.of("Bad Name:/x\nrelative:path"));
        fields.put("web-interfaces", List.of("docs | Docs\nui | UI | /ui | 99999"));
        fields.put("port", List.of("0"));

        SubmitResult result = type.settingsPage().submit(config(Settings.EMPTY), new FormData(fields), new Pages());

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Invalid.class, invalid -> assertThat(invalid.page().value())
                .contains("Port must be").contains("\"not a variable\" is no NAME=value").contains("UNSET has no stored value")
                .contains("HF_TOKEN is both").contains("Invalid volume name: Bad Name").contains("absolute path: path")
                .contains("\"docs | Docs\"").contains("\"ui | UI | /ui | 99999\""));
    }

    private Map<String, List<String>> form() {
        Map<String, List<String>> fields = new HashMap<>();
        fields.put("image", List.of("vllm/vllm-openai:v0.11.0"));
        fields.put("entrypoint", List.of(""));
        fields.put("command", List.of("--model\n  Qwen/Qwen3-8B\n"));
        fields.put("environment", List.of("VLLM_LOGGING=debug=1"));
        fields.put("secret-environment", List.of(""));
        fields.put("volumes", List.of("hf-cache:/root/.cache/huggingface\nconfig:/config:ro"));
        fields.put("port", List.of("8000"));
        fields.put("apis", List.of("openai", "unknown"));
        fields.put("web-interfaces", List.of("docs | API docs | /docs\nmetrics | Metrics | / | 9100"));
        return fields;
    }

    private Settings saved(Map<String, List<String>> fields) {
        return saved(type.defaultSettings(), fields);
    }

    private Settings saved(Settings stored, Map<String, List<String>> fields) {
        SubmitResult result = type.settingsPage().submit(config(stored), new FormData(fields), new Pages());
        assertThat(result).isInstanceOf(SubmitResult.Saved.class);
        return ((SubmitResult.Saved) result).settings();
    }

    private LlmServiceConfig config(Settings settings) {
        return new LlmServiceConfig("s1", "vLLM", settings, List.of());
    }

    private record Models(String body) implements ServiceConnection {

        @Override
        public HttpResult get(String path) {
            return new HttpResult(path.equals("/v1/models") ? 200 : 404, body);
        }

        @Override
        public HttpResult post(String path, String json) {
            return new HttpResult(404, "");
        }

        @Override
        public HttpResult delete(String path, String json) {
            return new HttpResult(404, "");
        }

        @Override
        public HttpResult postStreaming(String path, String json, Predicate<String> lines) {
            return new HttpResult(404, "");
        }
    }

    private static final class Pages implements PageContext {

        @Override
        public Html render(String template, Map<String, Object> variables) {
            return new Html(template + " " + variables.get("errors"));
        }

        @Override
        public List<RoutingTarget> services() {
            return List.of();
        }

        @Override
        public List<String> modelsOf(String service) {
            return List.of();
        }

        @Override
        public Optional<ServiceConnection> connectionTo(String service) {
            return Optional.empty();
        }
    }
}
