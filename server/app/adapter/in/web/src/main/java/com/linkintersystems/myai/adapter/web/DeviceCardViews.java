package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.MetricSample;
import com.linkintersystems.myai.port.in.device.DeviceCard;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

final class DeviceCardViews {

    private static final double GIGABYTE = 1024.0 * 1024 * 1024;
    private static final double HOTTEST = 110.0;
    private static final String NONE = "—";

    private final BarCompression bars;

    DeviceCardViews(BarCompression bars) {
        this.bars = Objects.requireNonNull(bars, "bars");
    }

    DeviceCardView of(DeviceCard card) {
        Optional<DeviceMetrics> metrics = card.metrics();
        return new DeviceCardView(card.device().id().value(), card.device().label(), card.device().name(), card.device().nameIdentified(), kind(card),
                metrics.flatMap(DeviceMetrics::loadPercent).map(load -> load + "%").orElse(NONE),
                metrics.map(this::memory).orElse(NONE),
                metrics.flatMap(DeviceMetrics::temperature).map(temperature -> String.format(Locale.ROOT, "%.0f °C", temperature)).orElse(NONE),
                metrics.flatMap(DeviceMetrics::power).map(power -> String.format(Locale.ROOT, "%.0f W", power)).orElse(NONE),
                metrics.flatMap(DeviceMetrics::clockMegahertz).map(clock -> clock + " MHz").orElse(NONE),
                new ThrottleViews().of(metrics.flatMap(DeviceMetrics::throttling)),
                bars.compress(card.history().stream().map(sample -> sample.memoryPercent().orElse(0)).toList()),
                bars.compress(card.history().stream().map(sample -> sample.loadPercent().orElse(0)).toList()),
                bars.compress(card.history().stream().map(this::temperatureHeight).toList()),
                bars.compress(powerBars(card)),
                bars.compress(clockBars(card)),
                card.assignedServices().stream()
                        .map(service -> new AssignedServiceView(service.id().value(), service.name().value(), service.status())).toList());
    }

    private String kind(DeviceCard card) {
        return switch (card.device().kind()) {
            case DISCRETE_GPU -> "GPU";
            case INTEGRATED_GPU -> "integrated GPU";
            case CPU -> "CPU";
        };
    }

    private String memory(DeviceMetrics metrics) {
        return metrics.memoryUsed().flatMap(used -> metrics.memoryTotal().map(total -> String.format(Locale.ROOT, "%.1f / %.1f GB",
                used / GIGABYTE, total / GIGABYTE))).orElse(NONE);
    }

    private int temperatureHeight(MetricSample sample) {
        return sample.temperature().map(temperature -> (int) Math.min(100, Math.round(100 * temperature / HOTTEST))).orElse(0);
    }

    private List<Integer> powerBars(DeviceCard card) {
        double scale = card.metrics().flatMap(DeviceMetrics::powerCap).filter(cap -> cap > 0).orElseGet(() -> highestPower(card));
        return card.history().stream()
                .map(sample -> sample.power().map(power -> (int) Math.min(100, Math.round(100 * power / scale))).orElse(0))
                .toList();
    }

    private double highestPower(DeviceCard card) {
        return card.history().stream().flatMap(sample -> sample.power().stream()).mapToDouble(Double::doubleValue)
                .filter(power -> power > 0).max().orElse(1.0);
    }

    private List<Integer> clockBars(DeviceCard card) {
        int scale = card.metrics().flatMap(DeviceMetrics::maxClockMegahertz).filter(max -> max > 0).orElseGet(() -> highestClock(card));
        return card.history().stream()
                .map(sample -> sample.clockMegahertz().map(clock -> (int) Math.min(100, Math.round(100.0 * clock / scale))).orElse(0))
                .toList();
    }

    private int highestClock(DeviceCard card) {
        return card.history().stream().flatMap(sample -> sample.clockMegahertz().stream()).mapToInt(Integer::intValue)
                .filter(clock -> clock > 0).max().orElse(1);
    }

    List<DeviceCardView> of(List<DeviceCard> cards) {
        return cards.stream().map(this::of).toList();
    }
}
