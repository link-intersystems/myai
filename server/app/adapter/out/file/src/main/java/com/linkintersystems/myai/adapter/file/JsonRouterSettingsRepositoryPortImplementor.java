package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class JsonRouterSettingsRepositoryPortImplementor implements RouterSettingsRepositoryPort {

    private static final String FILE_NAME = "router.json";

    private final Path dataDirectory;

    public JsonRouterSettingsRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized RouterSettings load() {
        return file().read().map(StoredRouterSettings::toDomain).orElse(RouterSettings.NONE);
    }

    @Override
    public synchronized void save(RouterSettings settings) {
        file().write(stored(settings));
    }

    private StoredRouterSettings stored(RouterSettings settings) {
        List<StoredRoutingStrategy> strategies = settings.strategies().stream()
                .map(strategy -> new StoredRoutingStrategy(strategy.id().value(), strategy.name().value(),
                        strategy.type().value(), strategy.settings(), strategy.apiMode().name(), strategy.effort().name()))
                .toList();
        return new StoredRouterSettings(settings.activeStrategy().map(RoutingStrategyId::value).orElse(null), strategies, null);
    }

    private JsonFile<StoredRouterSettings> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record StoredRouterSettings(String activeStrategy, List<StoredRoutingStrategy> routingStrategies,
            Map<String, Map<String, String>> strategies) {

        RouterSettings toDomain() {
            List<RoutingStrategyConfig> configs = routingStrategies == null ? typeSettings() : configured();
            Optional<RoutingStrategyId> active = Optional.ofNullable(activeStrategy).map(RoutingStrategyId::new)
                    .filter(id -> configs.stream().anyMatch(config -> config.id().equals(id)));
            return new RouterSettings(active, configs);
        }

        private List<RoutingStrategyConfig> configured() {
            return routingStrategies.stream().map(StoredRoutingStrategy::toDomain).toList();
        }

        private List<RoutingStrategyConfig> typeSettings() {
            if (strategies == null) {
                return List.of();
            }
            return strategies.entrySet().stream()
                    .map(type -> new StoredRoutingStrategy(type.getKey(), type.getKey(), type.getKey(), type.getValue(), null, null).toDomain())
                    .toList();
        }
    }

    record StoredRoutingStrategy(String id, String name, String type, Map<String, String> settings, String apiMode,
            String effort) {

        RoutingStrategyConfig toDomain() {
            return new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name),
                    new RoutingStrategyTypeId(type), settings == null ? Map.of() : settings, storedApiMode(), storedEffort());
        }

        private EffortOverride storedEffort() {
            return effort == null ? EffortOverride.NONE : EffortOverride.valueOf(effort);
        }

        private RouterApiMode storedApiMode() {
            return apiMode == null ? RouterApiMode.OPENAI : RouterApiMode.valueOf(apiMode);
        }
    }
}
