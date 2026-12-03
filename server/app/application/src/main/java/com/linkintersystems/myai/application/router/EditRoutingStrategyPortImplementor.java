package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.plugin.PluginPageContext;
import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategyChanges;
import com.linkintersystems.myai.port.in.router.RoutingStrategyEditor;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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
    public RoutingStrategyEditor editor(RoutingStrategyId id) {
        RoutingStrategyConfig strategy = strategies().require(id);
        ProvidedRoutingStrategyType type = types.require(strategy.type());
        Html page = type.type().settingsPage().render(stored(strategy), pageContext(type));
        return editor(strategy, type, page);
    }

    @Override
    public synchronized StrategyEditOutcome submit(RoutingStrategyId id, RoutingStrategyChanges changes) {
        Objects.requireNonNull(changes, "changes");
        RoutingStrategyConfig strategy = strategies().require(id);
        ProvidedRoutingStrategyType type = types.require(strategy.type());
        strategies().requireUniqueName(changes.name(), Optional.of(id));
        SubmitResult result = type.type().settingsPage()
                .submit(stored(strategy), new FormData(changes.pluginFields()), pageContext(type));
        return switch (result) {
            case SubmitResult.Saved saved -> save(strategy, changes, saved.settings());
            case SubmitResult.Invalid invalid -> new StrategyEditOutcome.Shown(editor(strategy, type, invalid.page()));
            case SubmitResult.Preview preview -> new StrategyEditOutcome.Shown(editor(strategy, type, preview.page()));
        };
    }

    private ConfiguredStrategies strategies() {
        return new ConfiguredStrategies(settings);
    }

    private Settings stored(RoutingStrategyConfig strategy) {
        return new Settings(strategy.settings(), Map.of());
    }

    private StrategyEditOutcome save(RoutingStrategyConfig strategy, RoutingStrategyChanges changes, Settings saved) {
        RoutingStrategyConfig changed = strategy.configured(changes.name(), saved.values())
                .answeringIn(changes.apiMode().orElse(strategy.apiMode()))
                .overridingEffort(changes.effort().orElse(strategy.effort()));
        settings.save(settings.load().with(changed));
        return new StrategyEditOutcome.Saved();
    }

    private RoutingStrategyEditor editor(RoutingStrategyConfig strategy, ProvidedRoutingStrategyType type, Html page) {
        return new RoutingStrategyEditor(strategy.id(), strategy.name(), type.type().displayName(),
                settings.load().isActive(strategy.id()), strategy.apiMode(), strategy.effort(), page.value());
    }

    private PageContext pageContext(ProvidedRoutingStrategyType type) {
        return new PluginPageContext(type.plugin().resources(), renderer, directory);
    }
}
