package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.nio.file.Path;
import java.util.LinkedHashMap;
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
        Map<String, Map<String, String>> strategies = new LinkedHashMap<>();
        settings.strategySettings().forEach((id, values) -> strategies.put(id.value(), values));
        return new StoredRouterSettings(settings.activeStrategy().map(RoutingStrategyTypeId::value).orElse(null), strategies);
    }

    private JsonFile<StoredRouterSettings> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    record StoredRouterSettings(String activeStrategy, Map<String, Map<String, String>> strategies) {

        RouterSettings toDomain() {
            Map<RoutingStrategyTypeId, Map<String, String>> settings = new LinkedHashMap<>();
            if (strategies != null) {
                strategies.forEach((id, values) -> settings.put(new RoutingStrategyTypeId(id), values));
            }
            return new RouterSettings(Optional.ofNullable(activeStrategy).map(RoutingStrategyTypeId::new), settings);
        }
    }
}
