package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.ConflictingService;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.LlmServiceCannotStartException;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class LlmServiceLifecycleController {

    private final LlmServiceLifecyclePort lifecycle;
    private final EditLlmServicePort edit;

    public LlmServiceLifecycleController(LlmServiceLifecyclePort lifecycle, EditLlmServicePort edit) {
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        this.edit = Objects.requireNonNull(edit, "edit");
    }

    @PostMapping("/services/{id}/start")
    public String start(@PathVariable String id, @RequestParam(defaultValue = "ASK") ConflictResolution resolution,
            @RequestParam(defaultValue = "") String from, Model model) {
        LlmServiceId serviceId = new LlmServiceId(id);
        try {
            StartOutcome outcome = lifecycle.start(serviceId, resolution);
            return switch (outcome) {
                case StartOutcome.Started started -> redirectBack(id, from);
                case StartOutcome.UrlNameConflict conflict -> conflictPage(serviceId, conflict.running(), "service-url-name-conflict", from, model);
                case StartOutcome.DeviceConflict conflict -> conflictPage(serviceId, conflict.running(), "service-conflict", from, model);
            };
        } catch (LlmServiceCannotStartException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
    }

    @PostMapping("/services/{id}/stop")
    public String stop(@PathVariable String id, @RequestParam(defaultValue = "") String from) {
        lifecycle.stop(new LlmServiceId(id));
        return redirectBack(id, from);
    }

    @PostMapping("/services/{id}/restart")
    public String restart(@PathVariable String id) {
        try {
            lifecycle.restart(new LlmServiceId(id));
            return "redirect:/services/" + id;
        } catch (LlmServiceCannotStartException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
    }

    private String conflictPage(LlmServiceId id, List<ConflictingService> running, String page, String from, Model model) {
        model.addAttribute("service", edit.editor(id));
        model.addAttribute("running", running);
        LifecycleOrigin origin = new LifecycleOrigin(from);
        model.addAttribute("from", origin.from());
        model.addAttribute("backTo", origin.page(id.value()));
        return page;
    }

    private String redirectBack(String id, String from) {
        return "redirect:" + new LifecycleOrigin(from).page(id);
    }
}
