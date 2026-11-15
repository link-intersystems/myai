package com.linkintersystems.myai.port.in.image;

import com.linkintersystems.myai.domain.image.ImageUpdateSettings;
import java.time.Duration;

public interface ImageUpdateSettingsPort {

    ImageUpdateSettings settings();

    void change(boolean enabled, Duration interval);
}
