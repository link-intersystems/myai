package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.image.ImageUpdateSettingsPort;
import java.time.Duration;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class ImageUpdatesController {

    static final String PATH = "/image-updates";

    private final ImageUpdateSettingsPort settings;

    public ImageUpdatesController(ImageUpdateSettingsPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @PostMapping(PATH)
    public String change(@RequestParam(defaultValue = "false") boolean enabled, @RequestParam String intervalHours,
            RedirectAttributes redirect) {
        try {
            settings.change(enabled, Duration.ofHours(Long.parseLong(intervalHours.strip())));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e instanceof NumberFormatException ? "Image versions are checked every 1 to 168 hours"
                    : e.getMessage());
        }
        return "redirect:/services";
    }
}
