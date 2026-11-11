package com.linkintersystems.dashboard;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The load and the temperature (hotspot, else edge) of every GPU over the last five minutes, sampled every
 * {@link #SAMPLE_SECONDS} seconds in the background so that the GPUs tab shows them from the moment it opens.
 */
@Component
public class GpuHistory {
    static final int SAMPLE_SECONDS = 5;
    static final int SAMPLES = 5 * 60 / SAMPLE_SECONDS;

    private final GpuService gpus;
    private final Map<String, ArrayDeque<Sample>> samples = new HashMap<>();

    public GpuHistory(GpuService gpus) {
        this.gpus = gpus;
    }

    @Scheduled(fixedRate = SAMPLE_SECONDS * 1000L)
    public void sample() {
        record(gpus.gpus());
    }

    synchronized void record(List<GpuService.Gpu> current) {
        var cards = current.stream().map(GpuService.Gpu::card).toList();
        samples.keySet().retainAll(cards);
        for (var gpu : current) {
            var history = samples.computeIfAbsent(gpu.card(), c -> new ArrayDeque<>());
            var hotspot = gpu.junctionTemp() != null;
            var celsius = hotspot ? gpu.junctionTemp() : gpu.edgeTemp();
            var temp = celsius == null ? null : new Temperature((int) Math.round(celsius), hotspot);
            history.addLast(new Sample(gpu.busyPercent(), temp));
            while (history.size() > SAMPLES) history.removeFirst();
        }
    }

    /** Per card, its last {@link #SAMPLES} loads (0 to 100), see {@link #series}. */
    public synchronized Map<String, List<Integer>> load() {
        return series(Sample::load);
    }

    /** Per card, its last {@link #SAMPLES} temperatures, see {@link #series}. */
    public synchronized Map<String, List<Temperature>> temperature() {
        return series(Sample::temp);
    }

    /** Oldest first, padded at the front with nulls for samples not taken yet; unreadable samples are null. */
    private <T> Map<String, List<T>> series(Function<Sample, T> value) {
        var result = new HashMap<String, List<T>>();
        samples.forEach((card, history) -> {
            var padded = new ArrayList<T>(Collections.nCopies(SAMPLES - history.size(), null));
            history.forEach(sample -> padded.add(value.apply(sample)));
            result.put(card, padded);
        });
        return result;
    }

    private record Sample(Integer load, Temperature temp) {
    }

    /**
     * A temperature in °C, of the hotspot (junction) or, on cards that report none, the edge. Hotspot is orange from
     * 90 °C and red above 100 °C (the R9700 throttles around 105–110 °C), edge from 70 °C and above 85 °C.
     */
    public record Temperature(int celsius, boolean hotspot) {
        /** cool, warm or hot. */
        public String getLevel() {
            var warm = hotspot ? 90 : 70;
            var hot = hotspot ? 100 : 85;
            return celsius > hot ? "hot" : celsius >= warm ? "warm" : "cool";
        }

        /** Bar height, 0 to 100 % of 0 to 110 °C. */
        public int getHeight() {
            return (int) Math.round(Math.clamp(celsius, 0, 110) * 100 / 110.0);
        }

        public String getLabel() {
            return (hotspot ? "hotspot " : "edge ") + celsius + " °C";
        }
    }
}
