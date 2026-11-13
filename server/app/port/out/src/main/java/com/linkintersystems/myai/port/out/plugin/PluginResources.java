package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import java.util.Optional;

public interface PluginResources {

    Optional<byte[]> read(PluginResourcePath path);
}
