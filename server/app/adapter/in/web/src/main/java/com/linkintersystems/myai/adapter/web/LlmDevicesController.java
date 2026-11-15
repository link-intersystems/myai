package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.device.ViewLlmDevicesPort;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public final class LlmDevicesController {

    private final ViewLlmDevicesPort devices;

    public LlmDevicesController(ViewLlmDevicesPort devices) {
        this.devices = Objects.requireNonNull(devices, "devices");
    }

    @GetMapping("/devices")
    public String page(Model model) {
        addCards(model);
        return "devices";
    }

    @GetMapping("/devices/cards")
    public String cards(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        addCards(model);
        return "devices :: cards";
    }

    private void addCards(Model model) {
        model.addAttribute("devices", new DeviceCardViews(new UncompressedBars()).of(devices.deviceCards()));
    }
}
