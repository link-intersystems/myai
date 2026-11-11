package com.linkintersystems.dashboard;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Instant;

/** Serves the GPUs tab ({@code /gpus}) and its refreshed part ({@code /gpus/metrics}). */
@Controller
public class GpuController {
    private final GpuService gpus;
    private final GpuHistory history;
    private final DashboardProperties properties;

    public GpuController(GpuService gpus, GpuHistory history, DashboardProperties properties) {
        this.gpus = gpus;
        this.history = history;
        this.properties = properties;
    }

    @GetMapping("/gpus")
    public String page(Model model) {
        model.addAttribute("refreshSeconds", properties.refreshSeconds());
        populate(model);
        return "gpus";
    }

    @GetMapping("/gpus/metrics")
    public String metrics(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        populate(model);
        return "gpus :: gpus";
    }

    private void populate(Model model) {
        model.addAttribute("gpus", gpus.gpus());
        model.addAttribute("loadHistory", history.load());
        model.addAttribute("tempHistory", history.temperature());
        model.addAttribute("sysfs", gpus.sysfs());
        model.addAttribute("checkedAt", Instant.now());
    }
}
