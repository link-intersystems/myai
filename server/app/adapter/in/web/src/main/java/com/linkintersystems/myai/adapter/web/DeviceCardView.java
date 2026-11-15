package com.linkintersystems.myai.adapter.web;

import java.util.List;

public record DeviceCardView(String id, String label, String name, boolean nameIdentified, String kind, String load, String memory, String temperature, String power,
        List<Integer> memoryBars, List<Integer> loadBars, List<Integer> temperatureBars, List<Integer> powerBars,
        List<AssignedServiceView> assignedServices) {
}
