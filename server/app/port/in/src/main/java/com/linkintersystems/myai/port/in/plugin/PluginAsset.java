package com.linkintersystems.myai.port.in.plugin;

import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import java.util.Objects;

public record PluginAsset(PluginResourcePath path, byte[] content) {

    public PluginAsset {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(content, "content");
    }
}
