package com.linkintersystems.dashboard;

import jakarta.validation.Valid;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
public class RouterConfigController {
    private final RouterConfigStore store;

    private final RouterModels models;

    private final DashboardProperties dashboard;

    private final RouterProperties router;

    public RouterConfigController(RouterConfigStore store, RouterModels models, DashboardProperties dashboard,
                                  RouterProperties router) {
        this.store = store;
        this.models = models;
        this.dashboard = dashboard;
        this.router = router;
    }

    @GetMapping("/router")
    public String page(Model model) {
        // A file that cannot be read must not lock the editor out: show the defaults, saving replaces it.
        Optional<RouterConfig> saved;
        try {
            saved = store.load();
        } catch (UncheckedIOException e) {
            saved = Optional.empty();
            model.addAttribute("loadError", e.getMessage());
        }
        var config = saved.orElseGet(store::defaults);
        RouterState state;
        try {
            state = store.state();
        } catch (UncheckedIOException e) {
            state = RouterState.ENABLED;
            model.addAttribute("loadError", e.getMessage());
        }
        model.addAttribute("state", state);
        model.addAttribute("serverNames", dashboard.servers().stream().map(DashboardProperties.Server::name).toList());
        var installed = models.installed();
        // Show each model under its installed name, so the dropdowns can preselect it.
        // A route without a server is shown with the server the router uses for it.
        model.addAttribute("config", new RouterConfig(
                RouterModels.canonical(config.routerModel(), installed.classifierModels()),
                config.instructions(), config.defaultRoute(),
                config.routes().stream().map(route -> {
                    var server = route.server() != null ? route.server() : router.modelServer();
                    return new RouterConfig.Route(route.name(),
                            RouterModels.canonical(route.model(), installed.forRoute(route.server())),
                            route.condition(), server);
                }).toList()));
        model.addAttribute("saved", saved.isPresent());
        model.addAttribute("modelServer", router.modelServer());
        // Null for servers that did not answer: their model field is free text.
        var modelsByServer = new LinkedHashMap<String, List<String>>();
        dashboard.servers().forEach(server -> modelsByServer.put(server.name(), installed.byServer().get(server.name())));
        if (router.modelServer() != null) {
            modelsByServer.put(router.modelServer(), installed.routeModels());
        }
        model.addAttribute("modelsByServer", modelsByServer);
        model.addAttribute("classifierModels", installed.classifierModels());
        return "router";
    }

    /**
     * Read by the router on every request; 404 means "nothing saved, use your own defaults".
     * While the router is disabled it gets the default route alone, so it does not classify;
     * while bypassed it gets only the server to forward every request to.
     * Servers' tokens are included only for the router, which asks directly: requests through nginx
     * (the router page, anyone on the LAN) carry X-Real-IP and get the table without them. X-Forwarded-For
     * cannot tell them apart, it is consumed by the forwarded-headers filter before it gets here.
     */
    @GetMapping("/api/router-config")
    public ResponseEntity<?> get(@RequestHeader(value = "X-Real-IP", required = false) String proxiedFor) {
        var withTokens = proxiedFor == null;
        var state = store.state();
        if (state.mode() == RouterState.Mode.BYPASSED) {
            // A server removed from the configuration since: route as if enabled.
            var target = server(state.bypassServer());
            if (target.isPresent()) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RouterBypass(
                        new RouterBypass.Target(target.get().name(), target.get().url().toString(),
                                withTokens ? token(target.get()) : null, state.bypassModel())));
            }
        }
        var saved = store.load();
        if (state.mode() == RouterState.Mode.DISABLED) {
            saved = Optional.of(saved.orElseGet(store::defaults).withOnlyDefaultRoute());
        }
        return saved
                .map(config -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(table(config, withTokens)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private RouterTable table(RouterConfig config, boolean withTokens) {
        List<RouterTable.Route> routes = config.routes().stream().map(route -> {
            // A server removed from the configuration since: the router's own Ollama.
            var target = route.server() != null ? server(route.server()) : Optional.<DashboardProperties.Server>empty();
            return new RouterTable.Route(route.name(), route.model(), route.condition(),
                    target.map(DashboardProperties.Server::name).orElse(null),
                    target.map(server -> server.url().toString()).orElse(null),
                    withTokens ? target.map(RouterConfigController::token).orElse(null) : null);
        }).toList();
        return new RouterTable(config.routerModel(), config.instructions(), config.defaultRoute(), routes);
    }

    private static String token(DashboardProperties.Server server) {
        return server.token() != null && !server.token().isBlank() ? server.token() : null;
    }

    @GetMapping("/api/router-state")
    public ResponseEntity<RouterState> state() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(store.state());
    }

    @PutMapping("/api/router-state")
    public ResponseEntity<RouterState> putState(@Valid @RequestBody RouterState state) {
        // The bypass target is only checked when it is used, so a stale one never blocks leaving bypass.
        if (state.mode() != RouterState.Mode.BYPASSED) {
            store.saveState(state);
            return ResponseEntity.ok(state);
        }
        if (state.bypassServer() != null && server(state.bypassServer()).isEmpty()) {
            throw new IllegalArgumentException("Unknown server: " + state.bypassServer());
        }
        if (state.bypassModel() != null && state.bypassServer() != null
                && !RouterModels.isInstalled(state.bypassModel(), models.installed().forRoute(state.bypassServer()))) {
            throw new IllegalArgumentException("Not installed on " + state.bypassServer() + ": " + state.bypassModel());
        }
        store.saveState(state);
        return ResponseEntity.ok(state);
    }

    private Optional<DashboardProperties.Server> server(String name) {
        return dashboard.servers().stream().filter(server -> server.name().equals(name)).findFirst();
    }

    @PutMapping("/api/router-config")
    public ResponseEntity<RouterConfig> put(@Valid @RequestBody RouterConfig config) {
        var installed = models.installed();
        var missing = new ArrayList<String>();
        if (!RouterModels.isInstalled(config.routerModel(), installed.classifierModels())) {
            missing.add(config.routerModel());
        }
        for (var route : config.routes()) {
            if (route.server() != null && server(route.server()).isEmpty()) {
                throw new IllegalArgumentException("Unknown server: " + route.server());
            }
            if (!RouterModels.isInstalled(route.model(), installed.forRoute(route.server()))) {
                missing.add(route.model());
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Not installed on the server: " + String.join(", ", missing));
        }
        store.save(config);
        return ResponseEntity.ok(config);
    }

    @DeleteMapping("/api/router-config")
    public ResponseEntity<Void> delete() {
        store.delete();
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> invalid(MethodArgumentNotValidException e) {
        return ResponseEntity.badRequest().body(e.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .distinct()
                .collect(Collectors.joining("; ")));
    }
}
