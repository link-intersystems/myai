package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class RoutingPageController {

    private final ListRoutingStrategiesPort strategies;
    private final ActivateRoutingStrategyPort activation;

    public RoutingPageController(ListRoutingStrategiesPort strategies, ActivateRoutingStrategyPort activation) {
        this.strategies = Objects.requireNonNull(strategies, "strategies");
        this.activation = Objects.requireNonNull(activation, "activation");
    }

    @GetMapping("/routing")
    public String page(Model model) {
        model.addAttribute("routing", strategies.strategies());
        return "routing";
    }

    @PostMapping("/routing/active")
    public String activate(@RequestParam String strategy, Model model) {
        try {
            activation.activate(new RoutingStrategyTypeId(strategy));
            return "redirect:/routing";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return page(model);
        }
    }
}
