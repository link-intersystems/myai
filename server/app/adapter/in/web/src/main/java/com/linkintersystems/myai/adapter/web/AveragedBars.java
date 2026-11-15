package com.linkintersystems.myai.adapter.web;

import java.util.List;
import java.util.stream.IntStream;

final class AveragedBars implements BarCompression {

    private final int count;

    AveragedBars(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("At least one bar is needed");
        }
        this.count = count;
    }

    @Override
    public List<Integer> compress(List<Integer> heights) {
        if (heights.size() <= count) {
            return List.copyOf(heights);
        }
        return IntStream.range(0, count).mapToObj(bar -> average(slice(heights, bar))).toList();
    }

    private List<Integer> slice(List<Integer> heights, int bar) {
        return heights.subList(bar * heights.size() / count, (bar + 1) * heights.size() / count);
    }

    private int average(List<Integer> heights) {
        return (int) Math.round(heights.stream().mapToInt(Integer::intValue).average().orElse(0));
    }
}
