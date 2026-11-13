package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.plugin.PluginPageContext;
import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategyEditor;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class EditRoutingStrategyPortImplementor implements EditRoutingStrategyPort {

    private final RoutingStrategyTypes types;
    private final RouterSettingsRepositoryPort settings;
    private final TemplateRenderingPort renderer;
    private final ServiceDirectory directory;

    public EditRoutingStrategyPortImplementor(RoutingStrategyTypes types, RouterSettingsRepositoryPort settings,
            TemplateRenderingPort renderer, ServiceDirectory directory) {
        this.types = Objects.requireNonNull(types, "types");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    @Override
    public RoutingStrategyEditor editor(RoutingStrategyTypeId id) {
        ProvidedRoutingStrategyType type = type(id);
        Html page = type.type().settingsPage().render(stored(type), pageContext(type));
        return editor(type, page);
    }

    @Override
    public synchronized StrategyEditOutcome submit(RoutingStrategyTypeId id, Map<String, List<String>> form) {
        Objects.requireNonNull(form, "form");
        ProvidedRoutingStrategyType type = type(id);
        SubmitResult result = type.type().settingsPage().submit(stored(type), new FormData(form), pageContext(type));
        return switch (result) {
            case SubmitResult.Saved saved -> save(type, saved.settings());
            case SubmitResult.Invalid invalid -> new StrategyEditOutcome.Shown(editor(type, invalid.page()));
            case SubmitResult.Preview preview -> new StrategyEditOutcome.Shown(editor(type, preview.page()));
        };
    }

    private ProvidedRoutingStrategyType type(RoutingStrategyTypeId id) {
        return types.find(Objects.requireNonNull(id, "id"))
                .orElseThrow(() -> new IllegalArgumentException("No plugin provides the routing strategy " + id));
    }

    private Settings stored(ProvidedRoutingStrategyType type) {
        return new Settings(settings.load().settingsOf(type.id()).orElse(type.type().defaultSettings().values()), Map.of());
    }

    private StrategyEditOutcome save(ProvidedRoutingStrategyType type, Settings saved) {
        RouterSettings router = settings.load();
        settings.save(router.withSettings(type.id(), saved.values()));
        return new StrategyEditOutcome.Saved();
    }

    private RoutingStrategyEditor editor(ProvidedRoutingStrategyType type, Html page) {
        boolean active = settings.load().activeStrategy().filter(type.id()::equals).isPresent();
        return new RoutingStrategyEditor(type.id(), type.type().displayName(), active, page.value());
    }

    private PageContext pageContext(ProvidedRoutingStrategyType type) {
        return new PluginPageContext(type.plugin().resources(), renderer, directory);
    }
}
