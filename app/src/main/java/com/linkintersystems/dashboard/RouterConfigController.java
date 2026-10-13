package com.linkintersystems.dashboard;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class RouterConfigController {
    private final RouterConfigStore store;

    // PROTOTYPE: enables the ?variant= layouts of the Router page (router-prototype.html).
    private final boolean prototype;

    public RouterConfigController(RouterConfigStore store, @Value("${myai.prototype:false}") boolean prototype) {
        this.store = store;
        this.prototype = prototype;
    }

    @GetMapping("/router")
    public String page(Model model, @RequestParam(defaultValue = "A") String variant) {
        var saved = store.load();
        model.addAttribute("saved", saved.isPresent());
        model.addAttribute("config", saved.orElseGet(store::defaults));
        model.addAttribute("prototype", prototype);
        model.addAttribute("variant", variant);
        return prototype && Set.of("B", "C", "D").contains(variant) ? "router-prototype" : "router";
    }

    /** Read by router.py on every request; 404 means "nothing saved, use your own defaults". */
    @GetMapping("/api/router-config")
    public ResponseEntity<RouterConfig> get() {
        return store.load()
                .map(config -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(config))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/api/router-config")
    public ResponseEntity<RouterConfig> put(@Valid @RequestBody RouterConfig config) {
        store.save(config);
        return ResponseEntity.ok(config);
    }

    @DeleteMapping("/api/router-config")
    public ResponseEntity<Void> delete() {
        store.delete();
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> invalid(MethodArgumentNotValidException e) {
        return ResponseEntity.badRequest().body(e.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .distinct()
                .collect(Collectors.joining("; ")));
    }
}
