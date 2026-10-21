package com.linkintersystems.dashboard;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The models installed on the servers the router uses. */
@Service
public class RouterModels {
    private final OllamaService service;
    private final RouterProperties properties;

    public RouterModels(OllamaService service, RouterProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    public Installed installed() {
        var servers = service.snapshot();
        var byServer = new HashMap<String, List<String>>();
        servers.forEach(server -> byServer.put(server.name(), names(servers, server.name())));
        return new Installed(names(servers, properties.modelServer()), names(servers, properties.classifierServer()),
                byServer);
    }

    private static List<String> names(List<OllamaService.ServerStatus> servers, String serverName) {
        return servers.stream()
                .filter(server -> server.name().equals(serverName))
                .filter(server -> server.error() == null && server.availableError() == null)
                .findFirst()
                .map(server -> server.available().stream().map(OllamaService.AvailableModel::name).toList())
                .orElse(null);
    }

    /**
     * Model names per server; a list is null when that server is not configured or did not answer.
     * {@code routeModels} are those of {@code router.model-server}, used by routes without a server of their own.
     */
    public record Installed(List<String> routeModels, List<String> classifierModels,
                            Map<String, List<String>> byServer) {
        public List<String> forRoute(String server) {
            return server == null ? routeModels : byServer.get(server);
        }
    }

    /** The installed name for a model, so that "name" finds "name:latest"; the model itself if not installed. */
    public static String canonical(String model, List<String> installed) {
        if (installed == null || model == null || installed.contains(model)) return model;
        return !model.contains(":") && installed.contains(model + ":latest") ? model + ":latest" : model;
    }

    public static boolean isInstalled(String model, List<String> installed) {
        return installed == null || installed.contains(canonical(model, installed));
    }
}
