package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.in.user.RegisterUserPort;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class LoginController {

    private final AuthenticateUserPort authentication;
    private final RegisterUserPort registration;
    private final RememberMePort rememberMe;

    public LoginController(AuthenticateUserPort authentication, RegisterUserPort registration, RememberMePort rememberMe) {
        this.authentication = Objects.requireNonNull(authentication, "authentication");
        this.registration = Objects.requireNonNull(registration, "registration");
        this.rememberMe = Objects.requireNonNull(rememberMe, "rememberMe");
    }

    @GetMapping("/login")
    public String page(Model model) {
        model.addAttribute("registrationOpen", registration.isOpen());
        model.addAttribute("rememberMe", rememberMe.settings().enabled());
        model.addAttribute("rememberDays", rememberMe.settings().duration().toDays());
        model.addAttribute("renewOnUse", rememberMe.settings().renewOnUse());
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String name, @RequestParam String password,
            @RequestParam(defaultValue = "false") boolean remember, HttpServletRequest request, HttpServletResponse response,
            Model model) {
        Optional<AuthenticatedUser> user = authentication.login(name, password);
        if (user.isEmpty()) {
            model.addAttribute("error", "Wrong user name or password, or the account is not approved yet");
            model.addAttribute("name", name);
            return page(model);
        }
        new SessionUser(request).logIn(user.get());
        if (remember && rememberMe.settings().enabled()) {
            new RememberMeCookie(request, response).set(rememberMe.remember(user.get().name()), rememberMe.settings().duration());
        }
        return "redirect:/";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        RememberMeCookie cookie = new RememberMeCookie(request, response);
        cookie.token().ifPresent(rememberMe::forget);
        cookie.clear();
        new SessionUser(request).logOut();
        return "redirect:/login";
    }
}
