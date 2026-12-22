package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.RememberMeSettings;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchView;
import com.linkintersystems.myai.port.in.service.LlmServiceBindingPort;
import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.in.user.ManageUsersPort;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class UsersController {

    private static final String USERS_TAB = "users";
    private static final String SETTINGS_TAB = "settings";
    private static final String SETTINGS_REDIRECT = "redirect:/users?tab=settings";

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
    public String page(@RequestParam(defaultValue = USERS_TAB) String tab, Model model) {
        return render(SETTINGS_TAB.equals(tab) ? SETTINGS_TAB : USERS_TAB, model);
    }

    private String usersPage(Model model) {
        return render(USERS_TAB, model);
    }

    private String settingsPage(Model model) {
        return render(SETTINGS_TAB, model);
    }

    private String render(String tab, Model model) {
        model.addAttribute("tab", tab);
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

    @PostMapping("/users/settings")
    public String changeSettings(@RequestParam MultiValueMap<String, String> fields, Model model) {
        UserSettingsForm form = new UserSettingsForm(fields);
        try {
            RememberMeSettings remembered = form.rememberMeForm().settings();
            ContainerFilesSettings files = form.containerFilesForm().settings();
            RegistrationMode mode = form.mode();
            users.changeRegistrationMode(mode);
            rememberMe.change(remembered);
            framing.frame(form.framed());
            binding.bind(form.bound());
            switchModelManagers(form.modelManagers());
            containerFiles.change(files);
            routerAccess.allowAnonymous(form.anonymous());
            return SETTINGS_REDIRECT + "&saved";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return settingsPage(model);
        }
    }

    @PostMapping("/users/registration")
    public String changeRegistration(@RequestParam RegistrationMode mode) {
        users.changeRegistrationMode(mode);
        return SETTINGS_REDIRECT;
    }

    @PostMapping("/users/router-access")
    public String changeRouterAccess(@RequestParam(defaultValue = "false") boolean anonymous) {
        routerAccess.allowAnonymous(anonymous);
        return SETTINGS_REDIRECT;
    }

    @PostMapping("/users/remember-me")
    public String changeRememberMe(@RequestParam(defaultValue = "false") boolean enabled, @RequestParam String days,
            @RequestParam(defaultValue = "false") boolean renewOnUse, Model model) {
        try {
            rememberMe.change(new RememberMeForm(enabled, days, renewOnUse).settings());
            return SETTINGS_REDIRECT;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return settingsPage(model);
        }
    }

    @PostMapping("/users/web-interfaces")
    public String changeWebInterfaces(@RequestParam(defaultValue = "false") boolean framed) {
        framing.frame(framed);
        return SETTINGS_REDIRECT;
    }

    @PostMapping("/users/service-binding")
    public String changeServiceBinding(@RequestParam(defaultValue = "false") boolean bound) {
        binding.bind(bound);
        return SETTINGS_REDIRECT;
    }

    @PostMapping("/users/model-manager")
    public String changeModelManagers(@RequestParam(name = "on", defaultValue = "") List<String> on) {
        switchModelManagers(on);
        return SETTINGS_REDIRECT;
    }

    private void switchModelManagers(List<String> on) {
        for (ModelManagerSwitchView current : modelManagers.switches()) {
            boolean wanted = on.contains(current.service().value());
            if (wanted && !current.on()) {
                modelManagers.switchOn(current.service());
            } else if (!wanted && current.on()) {
                modelManagers.switchOff(current.service());
            }
        }
    }

    @PostMapping("/users/container-files")
    public String changeContainerFiles(@RequestParam(defaultValue = "false") boolean enabled, @RequestParam String budgetSeconds,
            @RequestParam String budgetMegabytes, @RequestParam String previewKilobytes, @RequestParam String maxEntries,
            Model model) {
        try {
            containerFiles.change(new ContainerFilesForm(enabled, budgetSeconds, budgetMegabytes, previewKilobytes, maxEntries).settings());
            return SETTINGS_REDIRECT;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return settingsPage(model);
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
            return usersPage(model);
        }
    }

    @PostMapping("/users/{name}/password")
    public String setPassword(@PathVariable String name, @RequestParam String password, Model model) {
        try {
            users.setPassword(name, password);
            return "redirect:/users?password=" + name;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return usersPage(model);
        }
    }

    @PostMapping("/users/{name}/delete")
    public String delete(@PathVariable String name, HttpServletRequest request, Model model) {
        try {
            users.delete(name, new SessionUser(request).current());
            return "redirect:/users";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return usersPage(model);
        }
    }
}
