package com.linkintersystems.myai.adapter.web;

import java.util.List;

final class UncompressedBars implements BarCompression {

    @Override
    public List<Integer> compress(List<Integer> heights) {
        return List.copyOf(heights);
    }
}
