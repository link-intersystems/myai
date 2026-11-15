package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.dashboard.ServiceCard;
import java.util.List;

final class ServiceCardViews {

    private final DeviceCardViews devices = new DeviceCardViews();

    List<ServiceCardView> of(List<ServiceCard> cards) {
        return cards.stream().map(card -> new ServiceCardView(card.service(), card.summary(), devices.of(card.devices()))).toList();
    }
}
