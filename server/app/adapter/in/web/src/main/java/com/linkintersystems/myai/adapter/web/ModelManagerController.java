package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerUnavailableException;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerView;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationId;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationOutcome;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class ModelManagerController {

    private static final String SECTION = "model-manager :: section";

    private final ModelManagerPort manager;
    private final ModelManagerSwitchPort switches;

    public ModelManagerController(ModelManagerPort manager, ModelManagerSwitchPort switches) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.switches = Objects.requireNonNull(switches, "switches");
    }

    @GetMapping("/services/{id}/models")
    public String section(@PathVariable String id, @RequestParam(defaultValue = "false") boolean open,
            HttpServletRequest request, Model model) {
        LlmServiceId service = new LlmServiceId(id);
        return render(service, request, model, () -> open ? manager.open(service) : manager.status(service),
                Optional.empty(), Optional.empty());
    }

    @PostMapping("/services/{id}/models/install")
    public String install(@PathVariable String id, @RequestParam String name, HttpServletRequest request, Model model) {
        LlmServiceId service = new LlmServiceId(id);
        ModelOperationOutcome outcome = manager.install(service, name, user(request));
        return render(service, request, model, () -> manager.status(service), refusal(outcome), Optional.empty());
    }

    @PostMapping("/services/{id}/models/remove")
    public String remove(@PathVariable String id, @RequestParam String name,
            @RequestParam(defaultValue = "false") boolean confirmed, HttpServletRequest request, Model model) {
        LlmServiceId service = new LlmServiceId(id);
        ModelOperationOutcome outcome = manager.remove(service, name, confirmed, user(request));
        Optional<ModelManagerSection.Confirmation> confirmation = outcome instanceof ModelOperationOutcome.NeedsConfirmation needs
                ? Optional.of(new ModelManagerSection.Confirmation(name, needs.loaded(), needs.routes()))
                : Optional.empty();
        return render(service, request, model, () -> manager.status(service), refusal(outcome), confirmation);
    }

    @PostMapping("/services/{id}/models/operations/{operation}/cancel")
    public String cancel(@PathVariable String id, @PathVariable String operation, HttpServletRequest request, Model model) {
        LlmServiceId service = new LlmServiceId(id);
        manager.cancel(service, new ModelOperationId(operation));
        return render(service, request, model, () -> manager.status(service), Optional.empty(), Optional.empty());
    }

    @PostMapping("/services/{id}/models/operations/{operation}/dismiss")
    public String dismiss(@PathVariable String id, @PathVariable String operation, HttpServletRequest request, Model model) {
        LlmServiceId service = new LlmServiceId(id);
        manager.dismiss(service, new ModelOperationId(operation));
        return render(service, request, model, () -> manager.status(service), Optional.empty(), Optional.empty());
    }

    @PostMapping("/services/{id}/models/switch")
    public String switchTo(@PathVariable String id, @RequestParam(defaultValue = "false") boolean on,
            HttpServletRequest request, Model model) {
        if (!new SessionUser(request).current().admin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins switch the model manager on or off");
        }
        LlmServiceId service = new LlmServiceId(id);
        if (on) {
            switches.switchOn(service);
        } else {
            switches.switchOff(service);
        }
        return render(service, request, model, () -> manager.open(service), Optional.empty(), Optional.empty());
    }

    @ExceptionHandler(ModelManagerUnavailableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public String unavailable(ModelManagerUnavailableException e) {
        return "<p class=\"error\">The model manager is switched off. Reload the page.</p>";
    }

    private String render(LlmServiceId service, HttpServletRequest request, Model model, ViewSource view,
            Optional<String> message, Optional<ModelManagerSection.Confirmation> confirmation) {
        ModelManagerSections sections = new ModelManagerSections(service.value(), new SessionUser(request).current().admin());
        ModelManagerSection section;
        if (!switches.supports(service)) {
            section = sections.unsupported();
        } else if (!switches.isOn(service)) {
            section = sections.switchedOff(true);
        } else {
            section = sectionOrSwitchedOff(sections, view, message, confirmation);
        }
        model.addAttribute("modelManager", section);
        return SECTION;
    }

    private ModelManagerSection sectionOrSwitchedOff(ModelManagerSections sections, ViewSource view,
            Optional<String> message, Optional<ModelManagerSection.Confirmation> confirmation) {
        try {
            return sections.of(view.view(), message, confirmation);
        } catch (ModelManagerUnavailableException e) {
            return sections.switchedOff(true);
        }
    }

    private Optional<String> refusal(ModelOperationOutcome outcome) {
        return outcome instanceof ModelOperationOutcome.Refused refused ? Optional.of(refused.reason()) : Optional.empty();
    }

    private UserName user(HttpServletRequest request) {
        AuthenticatedUser current = new SessionUser(request).current();
        return new UserName(current.name());
    }

    private interface ViewSource {

        ModelManagerView view();
    }
}
