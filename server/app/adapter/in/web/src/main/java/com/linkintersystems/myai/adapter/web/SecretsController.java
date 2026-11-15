package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.registry.RegistryCredentialSummary;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.port.in.registry.ManageRegistryCredentialsPort;
import com.linkintersystems.myai.port.in.registry.SaveRegistryCredentialResult;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public final class SecretsController {

    static final String PATH = "/secrets";
    private static final String REDIRECT = "redirect:" + PATH;

    private final ManageRegistryCredentialsPort credentials;

    public SecretsController(ManageRegistryCredentialsPort credentials) {
        this.credentials = Objects.requireNonNull(credentials, "credentials");
    }

    @GetMapping(PATH)
    public String page(@RequestParam Optional<String> replace, Model model) {
        model.addAttribute("credentials", credentials.credentials());
        replace.flatMap(this::credentialOf).ifPresent(summary -> {
            model.addAttribute("registry", summary.registry().value());
            model.addAttribute("userName", summary.userName());
            model.addAttribute("replacing", true);
        });
        return "secrets";
    }

    @PostMapping(PATH + "/registry-credentials")
    public String save(@RequestParam String registry, @RequestParam String userName, @RequestParam String secret,
            RedirectAttributes redirect) {
        SaveRegistryCredentialResult result = credentials.save(registry, userName, secret);
        if (!(result instanceof SaveRegistryCredentialResult.Saved)) {
            redirect.addFlashAttribute("registry", registry);
            redirect.addFlashAttribute("userName", userName);
        }
        switch (result) {
            case SaveRegistryCredentialResult.Saved saved ->
                    redirect.addFlashAttribute("notice", "Saved the registry credential for " + saved.credential().registry() + ".");
            case SaveRegistryCredentialResult.Invalid invalid -> {
                redirect.addFlashAttribute("invalidField", invalid.field());
                redirect.addFlashAttribute("error", invalid.message());
            }
            case SaveRegistryCredentialResult.LoginFailed failed ->
                    redirect.addFlashAttribute("error", "Login failed: " + failed.reason() + ". Nothing was saved.");
            case SaveRegistryCredentialResult.RegistryUnreachable unreachable ->
                    redirect.addFlashAttribute("error", "The registry could not be reached: " + unreachable.reason() + ". Nothing was saved.");
        }
        return REDIRECT;
    }

    @PostMapping(PATH + "/registry-credentials/remove")
    public String remove(@RequestParam String registry, RedirectAttributes redirect) {
        RegistryHost host = new RegistryHost(registry);
        credentials.remove(host);
        redirect.addFlashAttribute("notice", "Removed the registry credential for " + host + ".");
        return REDIRECT;
    }

    private Optional<RegistryCredentialSummary> credentialOf(String registry) {
        return credentials.credentials().stream().filter(summary -> summary.registry().value().equals(registry)).findFirst();
    }
}
