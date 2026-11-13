package com.linkintersystems.myai.domain.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.entry;

import java.util.List;
import org.junit.jupiter.api.Test;

class AutomaticUpdatePolicyTest {

    @Test
    void plainEntryUpdatesIfPresentAndPlusEntryAlsoInstalls() {
        AutomaticUpdatePolicy policy = new AutomaticUpdatePolicy(List.of("ollama", " +strata ", "", "  "));

        assertThat(policy.rules()).containsExactly(
                entry(new PluginId("ollama"), UpdateRule.UPDATE_IF_PRESENT),
                entry(new PluginId("strata"), UpdateRule.INSTALL_OR_UPDATE));
    }

    @Test
    void rejectsInvalidPluginIds() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AutomaticUpdatePolicy(List.of("Not Valid")));
    }
}
