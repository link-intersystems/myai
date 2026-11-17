package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.port.in.profile.LlmProfileChoice;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

final class EndedProfileNotice {

    static final String ATTRIBUTE = "endedProfile";

    private final SwitchLlmProfilePort switcher;

    EndedProfileNotice(SwitchLlmProfilePort switcher) {
        this.switcher = Objects.requireNonNull(switcher, "switcher");
    }

    void after(Runnable change, RedirectAttributes attributes) {
        Objects.requireNonNull(change, "change");
        after(() -> {
            change.run();
            return null;
        }, attributes);
    }

    <T> T after(Supplier<T> change, RedirectAttributes attributes) {
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(attributes, "attributes");
        Optional<LlmProfileName> before = activeProfile();
        T result = change.get();
        before.filter(ended -> activeProfile().isEmpty())
                .ifPresent(ended -> attributes.addFlashAttribute(ATTRIBUTE, ended.value()));
        return result;
    }

    private Optional<LlmProfileName> activeProfile() {
        return switcher.choices().profiles().stream().filter(LlmProfileChoice::active).map(LlmProfileChoice::name).findFirst();
    }
}
