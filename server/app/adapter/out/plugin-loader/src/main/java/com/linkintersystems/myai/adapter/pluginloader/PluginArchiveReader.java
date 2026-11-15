package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.plugin.api.PluginManifest;
import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveDigest;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

final class PluginArchiveReader {

    PluginArchive read(Path file) throws IOException {
        try (JarFile jar = new JarFile(file.toFile())) {
            Attributes attributes = Optional.ofNullable(jar.getManifest()).map(Manifest::getMainAttributes)
                    .orElseThrow(() -> new IOException("no manifest"));
            return new PluginArchive(descriptor(attributes), file, digest(file));
        }
    }

    private PluginArchiveDigest digest(Path file) throws IOException {
        try (InputStream content = Files.newInputStream(file)) {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            content.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(), sha256));
            return new PluginArchiveDigest(HexFormat.of().formatHex(sha256.digest()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private PluginDescriptor descriptor(Attributes attributes) throws IOException {
        return new PluginDescriptor(
                new PluginId(required(attributes, PluginManifest.ID)),
                new PluginVersion(required(attributes, PluginManifest.VERSION)),
                new PluginApiVersion(required(attributes, PluginManifest.API_VERSION)));
    }

    private String required(Attributes attributes, String name) throws IOException {
        String value = attributes.getValue(name);
        if (value == null) {
            throw new IOException("manifest attribute " + name + " is missing");
        }
        return value.strip();
    }
}
