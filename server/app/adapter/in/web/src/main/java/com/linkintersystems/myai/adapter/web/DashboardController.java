package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.dashboard.DashboardView;
import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public final class DashboardController {

    private final ViewDashboardPort dashboard;

    public DashboardController(ViewDashboardPort dashboard) {
        this.dashboard = Objects.requireNonNull(dashboard, "dashboard");
    }

    @GetMapping("/")
    public String page(Model model) {
        addCards(model);
        return "dashboard";
    }

    @GetMapping("/dashboard/cards")
    public String cards(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        addCards(model);
        return "dashboard :: cards";
    }

    private void addCards(Model model) {
        DashboardView view = dashboard.dashboard();
        DeviceCardViews deviceViews = new DeviceCardViews();
        model.addAttribute("services", new ServiceCardViews(deviceViews).of(view.services()));
        model.addAttribute("devices", deviceViews.of(view.devices()));
    }
}
