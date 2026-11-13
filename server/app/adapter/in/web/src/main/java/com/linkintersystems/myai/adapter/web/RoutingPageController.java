package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategyEditor;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class RoutingPageController {

    private final ListRoutingStrategiesPort strategies;
    private final ActivateRoutingStrategyPort activation;
    private final EditRoutingStrategyPort editing;

    public RoutingPageController(ListRoutingStrategiesPort strategies, ActivateRoutingStrategyPort activation,
            EditRoutingStrategyPort editing) {
        this.strategies = Objects.requireNonNull(strategies, "strategies");
        this.activation = Objects.requireNonNull(activation, "activation");
        this.editing = Objects.requireNonNull(editing, "editing");
    }

    @GetMapping("/routing/{strategy}")
    public String editor(@PathVariable String strategy, Model model) {
        return editorPage(editing.editor(new RoutingStrategyTypeId(strategy)), model);
    }

    @PostMapping("/routing/{strategy}")
    public String submit(@PathVariable String strategy, @RequestParam MultiValueMap<String, String> form, Model model) {
        StrategyEditOutcome outcome = editing.submit(new RoutingStrategyTypeId(strategy), form);
        return switch (outcome) {
            case StrategyEditOutcome.Saved saved -> "redirect:/routing/" + strategy + "?saved";
            case StrategyEditOutcome.Shown shown -> editorPage(shown.editor(), model);
        };
    }

    private String editorPage(RoutingStrategyEditor editor, Model model) {
        model.addAttribute("strategy", editor);
        return "routing-strategy";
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
