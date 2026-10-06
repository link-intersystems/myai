package com.linkintersystems.dashboard;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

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

    private void populate(Model model) {
        model.addAttribute("servers", service.snapshot());
    }
}
