package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.profile.LlmProfilesPort;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public final class LlmProfilesLinks {

    private final LlmProfilesPort profiles;
    private final SwitchLlmProfilePort switcher;

    public LlmProfilesLinks(LlmProfilesPort profiles, SwitchLlmProfilePort switcher) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.switcher = Objects.requireNonNull(switcher, "switcher");
    }

    @ModelAttribute("profilesEnabled")
    public boolean enabled() {
        return profiles.enabled();
    }

    @ModelAttribute("profileSwitching")
    public ProfileSwitching switching(HttpServletRequest request) {
        return new ProfileSwitching(switcher, new ProfileSwitchSession(request));
    }
}
