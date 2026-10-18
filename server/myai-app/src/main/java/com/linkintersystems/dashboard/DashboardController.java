package com.linkintersystems.dashboard;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DashboardController {
    private final OllamaService service;
    private final DashboardProperties properties;

    public DashboardController(OllamaService service, DashboardProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("refreshSeconds", properties.refreshSeconds());
        populate(model);
        return "dashboard";
    }

    @GetMapping("/dashboard/servers")
    public String servers(Model model, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        populate(model);
        return "dashboard :: servers";
    }

    @PostMapping("/dashboard/servers/{server}/pull")
    public ResponseEntity<Void> pull(@PathVariable String server, @RequestParam String model) {
        service.pull(server, model);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/dashboard/servers/{server}/load")
    public ResponseEntity<Void> load(@PathVariable String server, @RequestParam String model) {
        service.load(server, model);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/dashboard/servers/{server}/stop")
    public ResponseEntity<Void> stop(@PathVariable String server, @RequestParam String model) {
        service.stop(server, model);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/dashboard/servers/{server}/models")
    public ResponseEntity<Void> delete(@PathVariable String server, @RequestParam String model) {
        service.delete(server, model);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> failed(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(e.getMessage());
    }

    private void populate(Model model) {
        model.addAttribute("servers", service.snapshot());
    }
}
