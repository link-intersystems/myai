package com.linkintersystems.myai.plugin.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ImageVersionTest {

    @Test
    void comparesNumberByNumber() {
        assertThat(version(0, 13, 0)).isGreaterThan(version(0, 12, 6));
        assertThat(version(0, 11, 10)).isGreaterThan(version(0, 11, 9));
        assertThat(version(1, 2, 3)).isEqualByComparingTo(version(1, 2, 3));
    }

    @Test
    void aLongerVersionWithTheSamePrefixIsNewer() {
        assertThat(version(1, 2, 0)).isGreaterThan(version(1, 2));
    }

    @Test
    void rejectsAnEmptyOrNegativeVersion() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageVersion(List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageVersion(List.of(1L, -1L)));
    }

    private ImageVersion version(long... numbers) {
        return new ImageVersion(Arrays.stream(numbers).boxed().toList());
    }
}
