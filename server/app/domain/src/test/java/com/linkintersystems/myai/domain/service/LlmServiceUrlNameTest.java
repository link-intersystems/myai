package com.linkintersystems.myai.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class LlmServiceUrlNameTest {

    @Test
    void acceptsLowercaseWordsJoinedByDashes() {
        assertThat(new LlmServiceUrlName("web-search-2").value()).isEqualTo("web-search-2");
    }

    @Test
    void rejectsOtherCharactersOuterOrDoubleDashesAndTooLongNames() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName(""));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("Web"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("web/search"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("-web"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("web--search"));
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("a".repeat(65)));
    }

    @Test
    void rejectsANameThatLooksLikeAServiceId() {
        assertThatIllegalArgumentException().isThrownBy(() -> new LlmServiceUrlName("0f8fad5b-d9cb-469f-a165-70867728950e"));
    }
}
