package com.linkintersystems.myai.plugins.openaicompatible;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OpenAiCompatiblePluginComponentTest {

    private final ExternalLlmServiceType type = (ExternalLlmServiceType) new OpenAiCompatiblePlugin().llmServiceTypes().getFirst();
    private final FakeService service = new FakeService();
    private final RecordingPageContext page = new RecordingPageContext();

    @Test
    void savesTheUrlWithoutTrailingSlashAsItsEndpoint() {
        Settings saved = saved(config(type.defaultSettings()), Map.of("url", " https://ai.fritz.box/strata/ "));

        assertThat(type.endpoint(config(saved))).hasToString("https://ai.fritz.box/strata");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://host", "https://user:pw@host", "https://host/?a=1", "https://host/#x", "host:8080", ""})
    void rejectsUrlsThatAreNoPlainHttpEndpoint(String url) {
        assertThat(type.settingsPage().submit(config(type.defaultSettings()), form(Map.of("url", url)), page))
                .isInstanceOf(SubmitResult.Invalid.class);
        assertThat(page.variables().get("error")).isNotNull();
    }

    @Test
    void keepsReplacesOrRemovesTheToken() {
        LlmServiceConfig withToken = config(type.defaultSettings().withSecret("token", Secret.REDACTED));

        assertThat(saved(withToken, Map.of("url", "http://h")).secret("token")).contains(Secret.REDACTED);
        assertThat(saved(withToken, Map.of("url", "http://h", "token", "n3w")).secret("token")).contains(new Secret("n3w"));
        assertThat(saved(withToken, Map.of("url", "http://h", "remove-token", "on")).secret("token")).isEmpty();
    }

    @Test
    void authenticatesWithItsTokenIfItHasOne() {
        assertThat(((BearerAuthenticated) type).bearerToken(config(type.defaultSettings()))).isEmpty();
        assertThat(((BearerAuthenticated) type).bearerToken(config(type.defaultSettings().withSecret("token", new Secret("t")))))
                .contains("t");
    }

    @Test
    void listsTheModelsOfV1Models() {
        service.respond("GET /v1/models", "{\"object\":\"list\",\"data\":[{\"id\":\"gpt-oss:120b\"},{\"id\":\"qwen3\"}]}");

        assertThat(type.availableModels(config(type.defaultSettings()), service)).containsExactly("gpt-oss:120b", "qwen3");
        ((ServicePanel) type).renderPanel(config(type.defaultSettings()), service, page);
        assertThat(page.variables()).containsEntry("models", List.of("gpt-oss:120b", "qwen3"));
    }

    @Test
    void summarizesWithItsModelsOnTheDashboard() {
        service.respond("GET /v1/models", "{\"object\":\"list\",\"data\":[{\"id\":\"qwen3\"}]}");

        assertThat(((ServicePanel) type).renderSummary(config(type.defaultSettings()), service, page)).isPresent();
        assertThat(page.variables()).containsEntry("models", List.of("qwen3"));
    }

    @Test
    void showsWhyTheServiceIsNotReachable() {
        ((ServicePanel) type).renderPanel(config(type.defaultSettings()), service, page);

        assertThat(page.variables().get("error")).asString().contains("404");
    }

    private Settings saved(LlmServiceConfig config, Map<String, String> fields) {
        SubmitResult result = type.settingsPage().submit(config, form(fields), page);
        assertThat(result).isInstanceOf(SubmitResult.Saved.class);
        return ((SubmitResult.Saved) result).settings();
    }

    private LlmServiceConfig config(Settings settings) {
        return new LlmServiceConfig("s1", "Remote", settings, List.of());
    }

    private FormData form(Map<String, String> fields) {
        return new FormData(fields.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, field -> List.of(field.getValue()))));
    }
}
