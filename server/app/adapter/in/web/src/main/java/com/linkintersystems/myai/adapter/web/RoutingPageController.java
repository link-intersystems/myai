package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.CreateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RemoveRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategyChanges;
import com.linkintersystems.myai.port.in.router.RoutingStrategyEditor;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNameTakenException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.in.router.StrategyEditOutcome;
import com.linkintersystems.myai.port.in.throughput.ThroughputMeteringPort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class RoutingPageController {

    static final String THROUGHPUT_PATH = "/routing/throughput";
    static final String NAME_FIELD = "strategy-name";
    static final String API_MODE_FIELD = "strategy-api-mode";
    static final String EFFORT_FIELD = "strategy-effort";

    private final ListRoutingStrategiesPort strategies;
    private final CreateRoutingStrategyPort creation;
    private final EditRoutingStrategyPort editing;
    private final RemoveRoutingStrategyPort removal;
    private final ActivateRoutingStrategyPort activation;
    private final ThroughputMeteringPort throughput;
    private final EndedProfileNotice notice;

    public RoutingPageController(ListRoutingStrategiesPort strategies, CreateRoutingStrategyPort creation,
            EditRoutingStrategyPort editing, RemoveRoutingStrategyPort removal, ActivateRoutingStrategyPort activation,
            ThroughputMeteringPort throughput, SwitchLlmProfilePort switcher) {
        this.strategies = Objects.requireNonNull(strategies, "strategies");
        this.creation = Objects.requireNonNull(creation, "creation");
        this.editing = Objects.requireNonNull(editing, "editing");
        this.removal = Objects.requireNonNull(removal, "removal");
        this.activation = Objects.requireNonNull(activation, "activation");
        this.throughput = Objects.requireNonNull(throughput, "throughput");
        this.notice = new EndedProfileNotice(switcher);
    }

    @GetMapping("/routing")
    public String page(Model model) {
        model.addAttribute("routing", strategies.strategies());
        model.addAttribute("throughputMetering", throughput.enabled());
        return "routing";
    }

    @PostMapping(THROUGHPUT_PATH)
    public String meterThroughput(@RequestParam(defaultValue = "false") boolean enabled) {
        throughput.enable(enabled);
        return "redirect:/routing";
    }

    @PostMapping("/routing")
    public String create(@RequestParam String type, @RequestParam String name, Model model) {
        try {
            RoutingStrategyId id = creation.create(new RoutingStrategyTypeId(type), new RoutingStrategyName(name));
            return "redirect:/routing/" + id;
        } catch (IllegalArgumentException | RoutingStrategyNameTakenException e) {
            return pageWithError(model, e);
        }
    }

    @GetMapping("/routing/{id}")
    public String editor(@PathVariable String id, Model model) {
        try {
            return editorPage(editing.editor(new RoutingStrategyId(id)), model, null);
        } catch (IllegalArgumentException e) {
            return pageWithError(model, e);
        }
    }

    @PostMapping("/routing/{id}")
    public String submit(@PathVariable String id, @RequestParam MultiValueMap<String, String> form, Model model) {
        RoutingStrategyId strategy = new RoutingStrategyId(id);
        try {
            StrategyEditOutcome outcome = editing.submit(strategy, changes(form));
            return switch (outcome) {
                case StrategyEditOutcome.Saved saved -> "redirect:/routing/" + id + "?saved";
                case StrategyEditOutcome.Shown shown -> editorPage(shown.editor(), model, null);
            };
        } catch (IllegalArgumentException | RoutingStrategyNameTakenException e) {
            return editorPage(editing.editor(strategy), model, e.getMessage());
        }
    }

    @PostMapping("/routing/{id}/delete")
    public String remove(@PathVariable String id) {
        removal.remove(new RoutingStrategyId(id));
        return "redirect:/routing";
    }

    @PostMapping("/routing/{id}/activate")
    public String activate(@PathVariable String id, Model model, RedirectAttributes attributes) {
        try {
            notice.after(() -> activation.activate(new RoutingStrategyId(id)), attributes);
            return "redirect:/routing";
        } catch (IllegalArgumentException | SwitchInProgressException e) {
            return pageWithError(model, e);
        }
    }

    @PostMapping("/routing/deactivate")
    public String deactivate(Model model, RedirectAttributes attributes) {
        try {
            notice.after(activation::deactivate, attributes);
            return "redirect:/routing";
        } catch (SwitchInProgressException e) {
            return pageWithError(model, e);
        }
    }

    @ExceptionHandler(RoutingStrategyNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(RoutingStrategyNotFoundException e, Model model) {
        return pageWithError(model, e);
    }

    private String pageWithError(Model model, RuntimeException e) {
        model.addAttribute("error", e.getMessage());
        return page(model);
    }

    private String editorPage(RoutingStrategyEditor editor, Model model, String error) {
        model.addAttribute("strategy", editor);
        model.addAttribute("error", error);
        model.addAttribute("nameField", NAME_FIELD);
        model.addAttribute("apiModeField", API_MODE_FIELD);
        model.addAttribute("effortField", EFFORT_FIELD);
        model.addAttribute("efforts", EffortOverride.values());
        return "routing-strategy";
    }

    private RoutingStrategyChanges changes(MultiValueMap<String, String> form) {
        RoutingStrategyName name = new RoutingStrategyName(String.valueOf(form.getFirst(NAME_FIELD)));
        Optional<RouterApiMode> apiMode = Optional.ofNullable(form.getFirst(API_MODE_FIELD)).map(RouterApiMode::valueOf);
        Optional<EffortOverride> effort = Optional.ofNullable(form.getFirst(EFFORT_FIELD)).map(EffortOverride::valueOf);
        Map<String, List<String>> pluginFields = new LinkedHashMap<>(form);
        pluginFields.remove(NAME_FIELD);
        pluginFields.remove(API_MODE_FIELD);
        pluginFields.remove(EFFORT_FIELD);
        return new RoutingStrategyChanges(name, apiMode, effort, pluginFields);
    }
}
