package com.linkintersystems.myai.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AveragedBarsTest {

    @Test
    void averagesEqualTimeSlicesInto10Bars() {
        List<Integer> heights = IntStream.range(0, 60).map(sample -> sample / 6 * 10).boxed().toList();

        assertThat(new AveragedBars(10).compress(heights)).containsExactly(0, 10, 20, 30, 40, 50, 60, 70, 80, 90);
    }

    @Test
    void spreadsAnUnevenSampleCountOverAllBars() {
        assertThat(new AveragedBars(2).compress(List.of(10, 20, 30, 40, 50))).containsExactly(15, 40);
    }

    @Test
    void keepsFewerSamplesThanBarsAsTheyAre() {
        assertThat(new AveragedBars(10).compress(List.of(5, 97))).containsExactly(5, 97);
    }

    @Test
    void needsAtLeastOneBar() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AveragedBars(0));
    }
}
