package com.linkintersystems.myai.port.out.image;

import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ImageUpdateCheckRepositoryPortMock implements ImageUpdateCheckRepositoryPort {

    private final Map<LlmServiceId, ImageUpdateCheck> checks = new LinkedHashMap<>();

    @Override
    public synchronized List<ImageUpdateCheck> findAll() {
        return List.copyOf(checks.values());
    }

    @Override
    public synchronized Optional<ImageUpdateCheck> find(LlmServiceId service) {
        return Optional.ofNullable(checks.get(service));
    }

    @Override
    public synchronized void save(ImageUpdateCheck check) {
        checks.put(check.service(), check);
    }

    @Override
    public synchronized void delete(LlmServiceId service) {
        checks.remove(service);
    }

    public synchronized int size() {
        return checks.size();
    }
}
