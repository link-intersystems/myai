package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import java.util.List;
import java.util.Objects;

final class ServiceCardViews {

    private final DeviceCardViews devices;

    ServiceCardViews(DeviceCardViews devices) {
        this.devices = Objects.requireNonNull(devices, "devices");
    }

    List<ServiceCardView> of(List<ServiceCard> cards) {
        return cards.stream().map(this::of).toList();
    }

    private ServiceCardView of(ServiceCard card) {
        return new ServiceCardView(card.service(), card.panel(), devices.of(card.devices()));
    }
}
