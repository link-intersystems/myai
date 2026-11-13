package com.linkintersystems.myai.adapter.web;

import java.util.List;

public record DeviceCardView(String id, String name, String kind, String load, String memory, String temperature, String power,
        List<Integer> loadBars, List<Integer> temperatureBars) {
}
