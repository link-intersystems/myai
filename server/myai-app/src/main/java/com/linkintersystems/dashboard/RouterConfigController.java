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

import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
public class RouterConfigController {
    private final RouterConfigStore store;

    private final RouterModels models;

    public RouterConfigController(RouterConfigStore store, RouterModels models) {
        this.store = store;
        this.models = models;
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
        boolean enabled;
        try {
            enabled = store.isEnabled();
        } catch (UncheckedIOException e) {
            enabled = true;
            model.addAttribute("loadError", e.getMessage());
        }
        model.addAttribute("enabled", enabled);
        var installed = models.installed();
        // Show each model under its installed name, so the dropdowns can preselect it.
        model.addAttribute("config", new RouterConfig(
                RouterModels.canonical(config.routerModel(), installed.classifierModels()),
                config.instructions(), config.defaultRoute(),
                config.routes().stream().map(route -> new RouterConfig.Route(route.name(),
                        RouterModels.canonical(route.model(), installed.routeModels()), route.condition())).toList()));
        model.addAttribute("saved", saved.isPresent());
        model.addAttribute("routeModels", installed.routeModels());
        model.addAttribute("classifierModels", installed.classifierModels());
        return "router";
    }

    /**
     * Read by router.py on every request; 404 means "nothing saved, use your own defaults".
     * While the router is disabled it gets the default route alone, so it does not classify.
     */
    @GetMapping("/api/router-config")
    public ResponseEntity<RouterConfig> get() {
        var saved = store.load();
        if (!store.isEnabled()) {
            saved = Optional.of(saved.orElseGet(store::defaults).withOnlyDefaultRoute());
        }
        return saved
                .map(config -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(config))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/api/router-state")
    public ResponseEntity<RouterState> state() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RouterState(store.isEnabled()));
    }

    @PutMapping("/api/router-state")
    public ResponseEntity<RouterState> putState(@Valid @RequestBody RouterState state) {
        store.setEnabled(state.enabled());
        return ResponseEntity.ok(state);
    }

    @PutMapping("/api/router-config")
    public ResponseEntity<RouterConfig> put(@Valid @RequestBody RouterConfig config) {
        var installed = models.installed();
        var missing = new ArrayList<String>();
        if (!RouterModels.isInstalled(config.routerModel(), installed.classifierModels())) {
            missing.add(config.routerModel());
        }
        config.routes().stream().map(RouterConfig.Route::model)
                .filter(routeModel -> !RouterModels.isInstalled(routeModel, installed.routeModels()))
                .forEach(missing::add);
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
