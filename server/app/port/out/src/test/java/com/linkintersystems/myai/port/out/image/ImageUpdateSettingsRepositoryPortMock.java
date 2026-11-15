package com.linkintersystems.myai.port.out.image;

import com.linkintersystems.myai.domain.image.ImageUpdateSettings;

public class ImageUpdateSettingsRepositoryPortMock implements ImageUpdateSettingsRepositoryPort {

    private ImageUpdateSettings settings = ImageUpdateSettings.DEFAULTS;

    @Override
    public synchronized ImageUpdateSettings load() {
        return settings;
    }

    @Override
    public synchronized void save(ImageUpdateSettings changed) {
        settings = changed;
    }
}
