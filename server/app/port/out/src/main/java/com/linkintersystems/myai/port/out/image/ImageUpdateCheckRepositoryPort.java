package com.linkintersystems.myai.port.out.image;

import com.linkintersystems.myai.domain.image.ImageUpdateCheck;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Optional;

public interface ImageUpdateCheckRepositoryPort {

    List<ImageUpdateCheck> findAll();

    Optional<ImageUpdateCheck> find(LlmServiceId service);

    void save(ImageUpdateCheck check);

    void delete(LlmServiceId service);
}
