package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.boot.testplugin.GreetingPlugin;
import com.linkintersystems.myai.boot.testplugin.GreetingRoutingPlugin;
import com.linkintersystems.myai.boot.testplugin.GreetingRoutingStrategyType;
import com.linkintersystems.myai.boot.testplugin.GreetingServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.PluginManifest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

final class TestPluginJar {

    private static final List<String> RESOURCES = List.of("templates/greeting.html", "templates/settings.html",
            "static/greeting.css");
    private static final List<PluginJar> JARS = List.of(
            new PluginJar("greeting", GreetingPlugin.class, List.of(GreetingPlugin.class, GreetingServiceType.class)),
            new PluginJar("greeting-routing", GreetingRoutingPlugin.class,
                    List.of(GreetingRoutingPlugin.class, GreetingRoutingStrategyType.class)));

    private final String apiVersion;

    TestPluginJar(String apiVersion) {
        this.apiVersion = Objects.requireNonNull(apiVersion, "apiVersion");
    }

    void writeTo(Path directory) throws IOException {
        Files.createDirectories(directory);
        for (PluginJar jar : JARS) {
            write(jar, directory.resolve(jar.id() + ".jar"));
        }
    }

    private void write(PluginJar jar, Path file) throws IOException {
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(file), manifest(jar.id()))) {
            for (Class<?> type : jar.classes()) {
                add(out, classFileName(type), resource("/" + classFileName(type)));
            }
            add(out, "META-INF/services/" + MyaiPlugin.class.getName(),
                    jar.plugin().getName().getBytes(StandardCharsets.UTF_8));
            for (String resource : RESOURCES) {
                add(out, resource, resource("/testplugin/" + resource));
            }
        }
    }

    private Manifest manifest(String id) {
        Manifest manifest = new Manifest();
        Attributes attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.putValue(PluginManifest.ID, id);
        attributes.putValue(PluginManifest.VERSION, "1.0");
        attributes.putValue(PluginManifest.API_VERSION, apiVersion);
        return manifest;
    }

    private String classFileName(Class<?> type) {
        return type.getName().replace('.', '/') + ".class";
    }

    private byte[] resource(String name) throws IOException {
        try (InputStream in = Objects.requireNonNull(getClass().getResourceAsStream(name), name)) {
            return in.readAllBytes();
        }
    }

    private void add(JarOutputStream out, String name, byte[] content) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(content);
        out.closeEntry();
    }

    private record PluginJar(String id, Class<?> plugin, List<Class<?>> classes) {
    }
}
