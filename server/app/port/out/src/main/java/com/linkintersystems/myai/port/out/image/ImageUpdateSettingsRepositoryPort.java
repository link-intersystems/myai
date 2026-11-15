package com.linkintersystems.myai.port.out.image;

import com.linkintersystems.myai.domain.image.ImageUpdateSettings;

public interface ImageUpdateSettingsRepositoryPort {

    ImageUpdateSettings load();

    void save(ImageUpdateSettings settings);
}
