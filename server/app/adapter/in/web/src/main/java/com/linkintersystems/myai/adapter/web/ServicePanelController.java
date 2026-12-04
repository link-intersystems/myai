package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class ServicePanelController {

    private static final Pattern ACTION = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private final ServicePanelPort panels;

    public ServicePanelController(ServicePanelPort panels) {
        this.panels = Objects.requireNonNull(panels, "panels");
    }

    @GetMapping(value = "/services/{id}/panel", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public ResponseEntity<String> panel(@PathVariable String id) {
        return ResponseEntity.of(panels.panel(new LlmServiceId(id)));
    }

    @PostMapping("/services/{id}/actions/{action}")
    public String act(@PathVariable String id, @PathVariable String action,
            @RequestParam MultiValueMap<String, String> form, RedirectAttributes redirect) {
        if (!ACTION.matcher(action).matches()) {
            throw new IllegalArgumentException("Invalid action " + action);
        }
        PanelActionOutcome outcome = panels.act(new LlmServiceId(id), action, form);
        redirect.addFlashAttribute(outcome.success() ? "notice" : "error", outcome.message());
        return "redirect:/services/" + id;
    }
}
