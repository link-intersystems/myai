package com.linkintersystems.myai.plugin.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ImageTagClassifierTest {

    private final ImageTagClassifier classifier = new ImageTagClassifier();

    @Test
    void readsTheVersionAndTheVariantAfterTheFirstDash() {
        assertThat(classifier.classify("0.12.3-rocm"))
                .contains(new ImageTag.Versioned("0.12.3-rocm", "rocm", new ImageVersion(List.of(0L, 12L, 3L))));
        assertThat(classifier.classify("0.13.0-rc1-rocm"))
                .contains(new ImageTag.Versioned("0.13.0-rc1-rocm", "rc1-rocm", new ImageVersion(List.of(0L, 13L, 0L))));
    }

    @Test
    void aTagWithoutSuffixHasTheEmptyVariant() {
        assertThat(classifier.classify("0.12.3")).contains(new ImageTag.Versioned("0.12.3", "", new ImageVersion(List.of(0L, 12L, 3L))));
    }

    @Test
    void latestAndMainAreFloating() {
        assertThat(classifier.classify("latest")).contains(new ImageTag.Floating("latest"));
        assertThat(classifier.classify("main")).contains(new ImageTag.Floating("main"));
    }

    @Test
    void otherTagsAreUnknown() {
        assertThat(classifier.classify("nightly-build")).isEmpty();
        assertThat(classifier.classify("rocm")).isEmpty();
        assertThat(classifier.classify("v1.2.3")).isEmpty();
        assertThat(classifier.classify("")).isEmpty();
    }

    @Test
    void numbersTooLongForAVersionAreUnknown() {
        assertThat(classifier.classify("1234567890123456789")).isEmpty();
    }
}
