package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.domain.service.WebInterfaceSelection;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class JsonLlmServiceRepositoryPortImplementor implements LlmServiceRepositoryPort {

    private static final String FILE_NAME = "llm-services.json";

    private final Path dataDirectory;

    public JsonLlmServiceRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized List<LlmService> findAll() {
        return file().read().orElse(List.of()).stream().map(StoredLlmService::toDomain).toList();
    }

    @Override
    public synchronized Optional<LlmService> find(LlmServiceId id) {
        return findAll().stream().filter(service -> service.id().equals(id)).findFirst();
    }

    @Override
    public synchronized void save(LlmService service) {
        List<LlmService> services = new ArrayList<>(findAll());
        services.removeIf(stored -> stored.id().equals(service.id()));
        services.add(service);
        store(services);
    }

    @Override
    public synchronized void delete(LlmServiceId id) {
        store(findAll().stream().filter(service -> !service.id().equals(id)).toList());
    }

    private void store(List<LlmService> services) {
        file().write(services.stream().map(StoredLlmService::new).toList());
    }

    private JsonFile<List<StoredLlmService>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    record StoredLlmService(String id, String name, String type, Map<String, String> settings, List<String> devices,
            List<String> webInterfaces, String urlName) {

        StoredLlmService(LlmService service) {
            this(service.id().value(), service.name().value(), service.type().value(), service.settings(),
                    service.devices().devices().stream().map(LlmDeviceId::value).sorted().toList(),
                    service.webInterfaces().chosen().map(names -> names.stream().map(WebInterfaceName::value).sorted().toList())
                            .orElse(null),
                    service.urlName().map(LlmServiceUrlName::value).orElse(null));
        }

        LlmService toDomain() {
            return new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId(type),
                    settings == null ? Map.of() : settings,
                    new DeviceAssignment(devices == null ? Set.of()
                            : devices.stream().map(LlmDeviceId::new).collect(Collectors.toSet())),
                    webInterfaces == null ? WebInterfaceSelection.DEFAULTS
                            : new WebInterfaceSelection(webInterfaces.stream().map(WebInterfaceName::new).collect(Collectors.toSet())),
                    Optional.ofNullable(urlName).map(LlmServiceUrlName::new));
        }
    }
}
