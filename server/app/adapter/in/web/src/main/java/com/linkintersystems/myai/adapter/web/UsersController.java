package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchView;
import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.RememberMeSettings;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import com.linkintersystems.myai.port.in.service.LlmServiceBindingPort;
import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.in.user.ManageUsersPort;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class UsersController {

    private final ManageUsersPort users;
    private final RouterAccessPort routerAccess;
    private final RememberMePort rememberMe;
    private final WebInterfaceFramingPort framing;
    private final LlmServiceBindingPort binding;
    private final ContainerFilesSettingsPort containerFiles;
    private final ModelManagerSwitchPort modelManagers;

    public UsersController(ManageUsersPort users, RouterAccessPort routerAccess, RememberMePort rememberMe,
            WebInterfaceFramingPort framing, LlmServiceBindingPort binding, ContainerFilesSettingsPort containerFiles,
            ModelManagerSwitchPort modelManagers) {
        this.users = Objects.requireNonNull(users, "users");
        this.routerAccess = Objects.requireNonNull(routerAccess, "routerAccess");
        this.rememberMe = Objects.requireNonNull(rememberMe, "rememberMe");
        this.framing = Objects.requireNonNull(framing, "framing");
        this.binding = Objects.requireNonNull(binding, "binding");
        this.containerFiles = Objects.requireNonNull(containerFiles, "containerFiles");
        this.modelManagers = Objects.requireNonNull(modelManagers, "modelManagers");
    }

    @GetMapping("/users")
    public String page(Model model) {
        model.addAttribute("users", users.users());
        model.addAttribute("mode", users.registrationMode().name());
        model.addAttribute("modes", List.of(RegistrationMode.values()));
        model.addAttribute("anonymousRouter", routerAccess.anonymousAllowed());
        model.addAttribute("rememberMe", rememberMe.settings().enabled());
        model.addAttribute("rememberDays", rememberMe.settings().duration().toDays());
        model.addAttribute("renewOnUse", rememberMe.settings().renewOnUse());
        model.addAttribute("framedWebInterfaces", framing.framed());
        model.addAttribute("servicesBound", binding.bound());
        model.addAttribute("containerFiles", containerFiles.settings());
        model.addAttribute("modelManagers", modelManagers.switches());
        return "users";
    }

    @PostMapping("/users/registration")
    public String changeRegistration(@RequestParam RegistrationMode mode) {
        users.changeRegistrationMode(mode);
        return "redirect:/users";
    }

    @PostMapping("/users/router-access")
    public String changeRouterAccess(@RequestParam(defaultValue = "false") boolean anonymous) {
        routerAccess.allowAnonymous(anonymous);
        return "redirect:/users";
    }

    @PostMapping("/users/remember-me")
    public String changeRememberMe(@RequestParam(defaultValue = "false") boolean enabled, @RequestParam String days,
            @RequestParam(defaultValue = "false") boolean renewOnUse, Model model) {
        try {
            rememberMe.change(new RememberMeSettings(enabled, Duration.ofDays(Long.parseLong(days.strip())), renewOnUse));
            return "redirect:/users";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e instanceof NumberFormatException ? "Remember me lasts 1 to 365 days" : e.getMessage());
            return page(model);
        }
    }

    @PostMapping("/users/web-interfaces")
    public String changeWebInterfaces(@RequestParam(defaultValue = "false") boolean framed) {
        framing.frame(framed);
        return "redirect:/users";
    }

    @PostMapping("/users/service-binding")
    public String changeServiceBinding(@RequestParam(defaultValue = "false") boolean bound) {
        binding.bind(bound);
        return "redirect:/users";
    }

    @PostMapping("/users/model-manager")
    public String changeModelManagers(@RequestParam(name = "on", defaultValue = "") List<String> on) {
        for (ModelManagerSwitchView current : modelManagers.switches()) {
            boolean wanted = on.contains(current.service().value());
            if (wanted && !current.on()) {
                modelManagers.switchOn(current.service());
            } else if (!wanted && current.on()) {
                modelManagers.switchOff(current.service());
            }
        }
        return "redirect:/users";
    }

    @PostMapping("/users/container-files")
    public String changeContainerFiles(@RequestParam(defaultValue = "false") boolean enabled, @RequestParam String budgetSeconds,
            @RequestParam String budgetMegabytes, @RequestParam String previewKilobytes, @RequestParam String maxEntries,
            Model model) {
        try {
            containerFiles.change(new ContainerFilesSettings(enabled,
                    new ReadBudget(Duration.ofSeconds(Long.parseLong(budgetSeconds.strip())),
                            Long.parseLong(budgetMegabytes.strip()) * 1024 * 1024),
                    Math.multiplyExact(Integer.parseInt(previewKilobytes.strip()), 1024), Integer.parseInt(maxEntries.strip())));
            return "redirect:/users";
        } catch (IllegalArgumentException | ArithmeticException e) {
            model.addAttribute("error", e instanceof NumberFormatException ? "Container files settings must be whole numbers" : e.getMessage());
            return page(model);
        }
    }

    @PostMapping("/users/{name}/approve")
    public String approve(@PathVariable String name) {
        users.approve(name);
        return "redirect:/users";
    }

    @PostMapping("/users/{name}/role")
    public String changeRole(@PathVariable String name, @RequestParam UserRole role, HttpServletRequest request, Model model) {
        try {
            users.changeRole(name, role, new SessionUser(request).current());
            return "redirect:/users";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return page(model);
        }
    }

    @PostMapping("/users/{name}/password")
    public String setPassword(@PathVariable String name, @RequestParam String password, Model model) {
        try {
            users.setPassword(name, password);
            return "redirect:/users?password=" + name;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return page(model);
        }
    }

    @PostMapping("/users/{name}/delete")
    public String delete(@PathVariable String name, HttpServletRequest request, Model model) {
        try {
            users.delete(name, new SessionUser(request).current());
            return "redirect:/users";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return page(model);
        }
    }
}
