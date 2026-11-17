package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotExternalException;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class ExternalLlmServiceActivationController {

    private final ExternalLlmServiceActivationPort activation;
    private final EndedProfileNotice notice;

    public ExternalLlmServiceActivationController(ExternalLlmServiceActivationPort activation, SwitchLlmProfilePort switcher) {
        this.activation = Objects.requireNonNull(activation, "activation");
        this.notice = new EndedProfileNotice(switcher);
    }

    @PostMapping("/services/{id}/activate")
    public String activate(@PathVariable String id, @RequestParam(defaultValue = "") String from, RedirectAttributes attributes) {
        try {
            notice.after(() -> activation.activate(new LlmServiceId(id)), attributes);
        } catch (LlmServiceNotExternalException | SwitchInProgressException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
        return redirectBack(id, from);
    }

    @PostMapping("/services/{id}/deactivate")
    public String deactivate(@PathVariable String id, @RequestParam(defaultValue = "") String from, RedirectAttributes attributes) {
        try {
            notice.after(() -> activation.deactivate(new LlmServiceId(id)), attributes);
        } catch (LlmServiceNotExternalException | SwitchInProgressException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
        return redirectBack(id, from);
    }

    private String redirectBack(String id, String from) {
        return "redirect:" + new LifecycleOrigin(from).page(id);
    }
}
