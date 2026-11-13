package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Optional;

public interface LlmServiceRepositoryPort {

    List<LlmService> findAll();

    Optional<LlmService> find(LlmServiceId id);

    void save(LlmService service);

    void delete(LlmServiceId id);
}
