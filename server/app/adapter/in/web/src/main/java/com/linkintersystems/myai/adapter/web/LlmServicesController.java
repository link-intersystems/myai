package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateSettingsPort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditOutcome;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceEditor;
import com.linkintersystems.myai.port.in.service.LlmServiceNameTakenException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotEditableException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public final class LlmServicesController {

    static final String NAME_FIELD = "service-name";
    static final String URL_NAME_FIELD = "service-url-name";
    static final String DEVICES_FIELD = "service-devices";
    static final String PICKED_IMAGE_FIELD = "service-image";
    static final String WEB_INTERFACES_FIELD = "service-web-interfaces";
    static final String WEB_INTERFACES_SHOWN_FIELD = "service-web-interfaces-shown";

    private final ListLlmServicesPort services;
    private final ListLlmServiceTypesPort types;
    private final CreateLlmServicePort create;
    private final EditLlmServicePort edit;
    private final RemoveLlmServicePort remove;
    private final ServicePanelPort panels;
    private final ImageUpdateSettingsPort imageUpdateSettings;
    private final ImageUpdateCheckPort imageUpdateChecks;

    public LlmServicesController(ListLlmServicesPort services, ListLlmServiceTypesPort types,
            CreateLlmServicePort create, EditLlmServicePort edit, RemoveLlmServicePort remove, ServicePanelPort panels,
            ImageUpdateSettingsPort imageUpdateSettings, ImageUpdateCheckPort imageUpdateChecks) {
        this.services = Objects.requireNonNull(services, "services");
        this.types = Objects.requireNonNull(types, "types");
        this.create = Objects.requireNonNull(create, "create");
        this.edit = Objects.requireNonNull(edit, "edit");
        this.remove = Objects.requireNonNull(remove, "remove");
        this.panels = Objects.requireNonNull(panels, "panels");
        this.imageUpdateSettings = Objects.requireNonNull(imageUpdateSettings, "imageUpdateSettings");
        this.imageUpdateChecks = Objects.requireNonNull(imageUpdateChecks, "imageUpdateChecks");
    }

    @GetMapping("/services")
    public String list(Model model) {
        model.addAttribute("services", services.services());
        model.addAttribute("types", types.types());
        model.addAttribute("imageUpdates", imageUpdateSettings.settings());
        model.addAttribute("imageUpdateProblems", imageUpdateChecks.problems());
        return "services";
    }

    @PostMapping("/services")
    public String create(@RequestParam String type, @RequestParam String name, Model model) {
        try {
            LlmServiceId id = create.create(new LlmServiceTypeId(type), new LlmServiceName(name));
            return "redirect:/services/" + id;
        } catch (IllegalArgumentException | LlmServiceNameTakenException e) {
            model.addAttribute("error", e.getMessage());
            return list(model);
        }
    }

    @GetMapping("/services/{id}")
    public String editor(@PathVariable String id, Model model) {
        return editorPage(edit.editor(new LlmServiceId(id)), model, null);
    }

    @PostMapping("/services/{id}")
    public String submit(@PathVariable String id, @RequestParam MultiValueMap<String, String> form, Model model) {
        LlmServiceId serviceId = new LlmServiceId(id);
        try {
            EditOutcome outcome = edit.submit(serviceId, changes(form));
            return switch (outcome) {
                case EditOutcome.Saved saved -> "redirect:/services/" + id + "?saved";
                case EditOutcome.Invalid invalid -> editorPage(invalid.editor(), model, null);
            };
        } catch (IllegalArgumentException | LlmServiceNameTakenException e) {
            return editorPage(edit.editor(serviceId), model, e.getMessage());
        }
    }

    @PostMapping("/services/{id}/delete")
    public String remove(@PathVariable String id) {
        remove.remove(new LlmServiceId(id));
        return "redirect:/services";
    }

    @ExceptionHandler(LlmServiceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(LlmServiceNotFoundException e, Model model) {
        model.addAttribute("error", e.getMessage());
        return list(model);
    }

    @ExceptionHandler(LlmServiceNotEditableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String notEditable(LlmServiceNotEditableException e, Model model) {
        model.addAttribute("error", e.getMessage());
        return list(model);
    }

    private String editorPage(LlmServiceEditor editor, Model model, String error) {
        model.addAttribute("service", editor);
        model.addAttribute("panel", panels.panel(editor.id()).orElse(null));
        if (error != null || !model.containsAttribute("error")) {
            model.addAttribute("error", error);
        }
        model.addAttribute("nameField", NAME_FIELD);
        model.addAttribute("urlNameField", URL_NAME_FIELD);
        model.addAttribute("devicesField", DEVICES_FIELD);
        model.addAttribute("pickedImageField", PICKED_IMAGE_FIELD);
        model.addAttribute("webInterfacesField", WEB_INTERFACES_FIELD);
        model.addAttribute("webInterfacesShownField", WEB_INTERFACES_SHOWN_FIELD);
        return "service";
    }

    private LlmServiceChanges changes(MultiValueMap<String, String> form) {
        LlmServiceName name = new LlmServiceName(String.valueOf(form.getFirst(NAME_FIELD)));
        Set<LlmDeviceId> devices = form.getOrDefault(DEVICES_FIELD, List.of()).stream()
                .map(LlmDeviceId::new).collect(Collectors.toSet());
        Map<String, List<String>> pluginFields = new LinkedHashMap<>(form);
        pluginFields.remove(NAME_FIELD);
        pluginFields.remove(URL_NAME_FIELD);
        pluginFields.remove(DEVICES_FIELD);
        pluginFields.remove(PICKED_IMAGE_FIELD);
        pluginFields.remove(WEB_INTERFACES_FIELD);
        pluginFields.remove(WEB_INTERFACES_SHOWN_FIELD);
        Optional<String> pickedImage = Optional.ofNullable(form.getFirst(PICKED_IMAGE_FIELD)).map(String::strip).filter(image -> !image.isEmpty());
        Optional<Set<String>> webInterfaces = form.containsKey(WEB_INTERFACES_SHOWN_FIELD)
                ? Optional.of(Set.copyOf(form.getOrDefault(WEB_INTERFACES_FIELD, List.of()))) : Optional.empty();
        Optional<String> urlName = Optional.ofNullable(form.getFirst(URL_NAME_FIELD));
        return new LlmServiceChanges(name, devices, pluginFields, pickedImage, webInterfaces, urlName);
    }
}
