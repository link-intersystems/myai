package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LlmServiceRepositoryPortMock implements LlmServiceRepositoryPort {

    private final Map<LlmServiceId, LlmService> services = new LinkedHashMap<>();

    @Override
    public List<LlmService> findAll() {
        return new ArrayList<>(services.values());
    }

    @Override
    public Optional<LlmService> find(LlmServiceId id) {
        return Optional.ofNullable(services.get(id));
    }

    @Override
    public void save(LlmService service) {
        services.put(service.id(), service);
    }

    @Override
    public void delete(LlmServiceId id) {
        services.remove(id);
    }
}
