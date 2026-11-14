package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.user.RegisterUserPort;
import com.linkintersystems.myai.port.in.user.RegistrationOutcome;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class RegistrationController {

    private final RegisterUserPort registration;

    public RegistrationController(RegisterUserPort registration) {
        this.registration = Objects.requireNonNull(registration, "registration");
    }

    @GetMapping("/register")
    public String page(Model model) {
        model.addAttribute("open", registration.isOpen());
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String name, @RequestParam String password, @RequestParam String repeated,
            Model model) {
        model.addAttribute("name", name);
        if (!password.equals(repeated)) {
            model.addAttribute("error", "The passwords differ");
            return page(model);
        }
        return switch (registration.register(name, password)) {
            case RegistrationOutcome.Active active -> {
                model.addAttribute("notice", "Registered: log in now.");
                yield page(model);
            }
            case RegistrationOutcome.AwaitingApproval awaiting -> {
                model.addAttribute("notice", "Registered: you can log in once an admin has approved your account.");
                yield page(model);
            }
            case RegistrationOutcome.Rejected rejected -> {
                model.addAttribute("error", rejected.reason());
                yield page(model);
            }
        };
    }
}
