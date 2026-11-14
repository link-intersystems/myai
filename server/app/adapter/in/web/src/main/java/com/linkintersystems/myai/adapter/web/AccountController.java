package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.user.ManageAccountPort;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class AccountController {

    private final ManageAccountPort account;

    public AccountController(ManageAccountPort account) {
        this.account = Objects.requireNonNull(account, "account");
    }

    @GetMapping("/account")
    public String page(HttpServletRequest request, Model model) {
        model.addAttribute("hasApiToken", account.hasApiToken(name(request)));
        return "account";
    }

    @PostMapping("/account/password")
    public String changePassword(@RequestParam String current, @RequestParam String changed, @RequestParam String repeated,
            HttpServletRequest request, Model model) {
        if (!changed.equals(repeated)) {
            model.addAttribute("error", "The new passwords differ");
            return page(request, model);
        }
        try {
            account.changePassword(name(request), current, changed);
            model.addAttribute("notice", "Password changed.");
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        return page(request, model);
    }

    @PostMapping("/account/api-token")
    public String renewApiToken(HttpServletRequest request, Model model) {
        model.addAttribute("apiToken", account.renewApiToken(name(request)));
        return page(request, model);
    }

    private String name(HttpServletRequest request) {
        return new SessionUser(request).current().name();
    }
}
