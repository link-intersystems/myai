package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfilesSwitchedOffException;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class ProfileSwitchController {

    static final String PATH = ProfilesController.PATH + "/switch";

    private final SwitchLlmProfilePort switcher;

    public ProfileSwitchController(SwitchLlmProfilePort switcher) {
        this.switcher = Objects.requireNonNull(switcher, "switcher");
    }

    @PostMapping(PATH)
    public String switchTo(@RequestParam(defaultValue = "") String profile,
            @RequestHeader(name = "Referer", required = false) String referer, HttpServletRequest request) {
        Optional<LlmProfileId> target = Optional.of(profile).filter(id -> !id.isBlank()).map(LlmProfileId::new);
        try {
            new ProfileSwitchSession(request).remember(switcher.switchTo(target));
        } catch (SwitchInProgressException | LlmProfilesSwitchedOffException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        } catch (LlmProfileNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
        return "redirect:" + back(referer);
    }

    @GetMapping(PATH)
    public String banner() {
        return "layout :: switch-banner";
    }

    @PostMapping(PATH + "/dismiss")
    public String dismiss(@RequestHeader(name = "Referer", required = false) String referer, HttpServletRequest request) {
        new ProfileSwitchSession(request).forget();
        return "redirect:" + back(referer);
    }

    private String back(String referer) {
        return new RefererPath(Optional.ofNullable(referer)).pageOrHome();
    }
}
