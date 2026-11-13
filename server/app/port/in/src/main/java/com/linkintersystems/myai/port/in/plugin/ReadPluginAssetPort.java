package com.linkintersystems.myai.port.in.plugin;

import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import java.util.Optional;

public interface ReadPluginAssetPort {

    Optional<PluginAsset> readAsset(PluginId plugin, PluginResourcePath path);
}
