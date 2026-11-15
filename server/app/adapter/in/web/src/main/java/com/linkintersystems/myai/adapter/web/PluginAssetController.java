package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import com.linkintersystems.myai.port.in.plugin.PluginAsset;
import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class PluginAssetController {

    private final ReadPluginAssetPort assets;

    public PluginAssetController(ReadPluginAssetPort assets) {
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    @GetMapping("/plugins/{plugin}/{*path}")
    public ResponseEntity<byte[]> asset(@PathVariable String plugin, @PathVariable String path) {
        return requested(plugin, path)
                .map(this::response)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private Optional<PluginAsset> requested(String plugin, String path) {
        try {
            return assets.readAsset(new PluginId(plugin), new PluginResourcePath(path.substring(1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private ResponseEntity<byte[]> response(PluginAsset asset) {
        MediaType type = MediaTypeFactory.getMediaType(asset.path().fileName()).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(type).body(asset.content());
    }
}
