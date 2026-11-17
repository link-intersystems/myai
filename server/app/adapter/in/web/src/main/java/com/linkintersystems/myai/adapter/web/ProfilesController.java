package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.profile.LlmProfileDraft;
import com.linkintersystems.myai.port.in.profile.LlmProfileNameTakenException;
import com.linkintersystems.myai.port.in.profile.LlmProfileNotFoundException;
import com.linkintersystems.myai.port.in.profile.LlmProfilesPort;
import com.linkintersystems.myai.port.in.profile.LlmProfilesView;
import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public final class ProfilesController {

    static final String PATH = "/profiles";
    static final String WARNINGS_PATH = PATH + "/warnings";
    private static final String NEW_PROFILE = "new";

    private final LlmProfilesPort profiles;

    public ProfilesController(LlmProfilesPort profiles) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    @GetMapping(PATH)
    public String page(@RequestParam Optional<String> edit, HttpServletRequest request, Model model) {
        LlmProfilesView view = profiles.profiles();
        Optional<ProfileForm> form = edit.filter(id -> isAdmin(request)).flatMap(id -> formFor(id, view));
        return page(view, form, null, model);
    }

    @PostMapping(PATH)
    public String create(@RequestParam String name, @RequestParam(name = "service", defaultValue = "") List<String> services,
            @RequestParam(defaultValue = "") String strategy, Model model) {
        ProfileForm form = new ProfileForm(Optional.empty(), name, services, strategy);
        try {
            profiles.create(draftOf(form));
            return "redirect:" + PATH;
        } catch (IllegalArgumentException | LlmProfileNameTakenException | LlmServiceNotFoundException
                | RoutingStrategyNotFoundException e) {
            return page(profiles.profiles(), Optional.of(form), e.getMessage(), model);
        }
    }

    @PostMapping(PATH + "/{id}")
    public String edit(@PathVariable String id, @RequestParam String name,
            @RequestParam(name = "service", defaultValue = "") List<String> services,
            @RequestParam(defaultValue = "") String strategy, HttpServletRequest request, Model model) {
        ProfileForm form = new ProfileForm(Optional.of(id), name, services, strategy);
        try {
            new ProfileSwitchSession(request).remember(profiles.edit(new LlmProfileId(id), draftOf(form)));
            return "redirect:" + PATH;
        } catch (IllegalArgumentException | LlmProfileNameTakenException | LlmServiceNotFoundException
                | RoutingStrategyNotFoundException | SwitchInProgressException e) {
            return page(profiles.profiles(), Optional.of(form), e.getMessage(), model);
        }
    }

    @PostMapping(PATH + "/{id}/delete")
    public String remove(@PathVariable String id) {
        profiles.remove(new LlmProfileId(id));
        return "redirect:" + PATH;
    }

    @PostMapping(PATH + "/feature")
    public String feature(@RequestParam(defaultValue = "false") boolean enabled) {
        profiles.enable(enabled);
        return "redirect:" + PATH;
    }

    @GetMapping(WARNINGS_PATH)
    @ResponseBody
    public List<String> warnings(@RequestParam(name = "service", defaultValue = "") List<String> services,
            @RequestParam(defaultValue = "") String strategy) {
        ProfileForm form = new ProfileForm(Optional.empty(), "draft", services, strategy);
        return profiles.warnings(draftOf(form)).stream().map(LlmProfileWarning::message).toList();
    }

    @ExceptionHandler(LlmProfileNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(LlmProfileNotFoundException e, Model model) {
        return page(profiles.profiles(), Optional.empty(), e.getMessage(), model);
    }

    private String page(LlmProfilesView view, Optional<ProfileForm> form, String error, Model model) {
        model.addAttribute("profiles", view);
        model.addAttribute("form", form.orElse(null));
        model.addAttribute("warnings", form.map(this::warningsOf).orElse(List.of()));
        model.addAttribute("error", error);
        return "profiles";
    }

    private List<String> warningsOf(ProfileForm form) {
        try {
            return warnings(form.services(), form.strategy());
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    private Optional<ProfileForm> formFor(String id, LlmProfilesView view) {
        if (id.equals(NEW_PROFILE)) {
            return Optional.of(new ProfileForm(Optional.empty(), "", List.of(), ""));
        }
        return view.profiles().stream().filter(profile -> profile.id().value().equals(id)).findFirst()
                .map(profile -> new ProfileForm(Optional.of(id), profile.name().value(),
                        profile.services().stream().map(service -> service.id().value()).toList(),
                        profile.routingStrategy().map(option -> option.id().value()).orElse("")));
    }

    private LlmProfileDraft draftOf(ProfileForm form) {
        return new LlmProfileDraft(new LlmProfileName(form.name()),
                form.services().stream().filter(service -> !service.isBlank()).map(LlmServiceId::new).collect(Collectors.toSet()),
                Optional.of(form.strategy()).filter(strategy -> !strategy.isBlank()).map(RoutingStrategyId::new));
    }

    private boolean isAdmin(HttpServletRequest request) {
        return new SessionUser(request).current().admin();
    }
}
