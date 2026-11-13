package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class PluginResourcesMock implements PluginResources {

    private final Map<PluginResourcePath, byte[]> resources = new HashMap<>();

    @Override
    public Optional<byte[]> read(PluginResourcePath path) {
        return Optional.ofNullable(resources.get(path)).map(byte[]::clone);
    }

    public void put(String path, String content) {
        resources.put(new PluginResourcePath(path), content.getBytes(StandardCharsets.UTF_8));
    }
}
