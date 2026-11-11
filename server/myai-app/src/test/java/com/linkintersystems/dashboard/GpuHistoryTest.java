package com.linkintersystems.dashboard;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class GpuHistoryTest {

    private static GpuService.Gpu gpu(String card, Integer busy) {
        return gpu(card, busy, null);
    }

    private static GpuService.Gpu gpu(String card, Integer busy, Double edge) {
        return gpu(card, busy, edge, null);
    }

    private static GpuService.Gpu gpu(String card, Integer busy, Double edge, Double junction) {
        return new GpuService.Gpu(card, null, null, busy, null, null, edge, junction, null, null, null);
    }

    @Test
    void keepsTheLastFiveMinutesOfEachCardOldestFirstPaddedAtTheFront() {
        var history = new GpuHistory(new GpuService(Path.of("missing")));
        for (var i = 0; i < GpuHistory.SAMPLES + 3; i++) history.record(List.of(gpu("card1", i % 101)));
        history.record(List.of(gpu("card1", null), gpu("card2", 40)));

        var card1 = history.load().get("card1");
        assertEquals(GpuHistory.SAMPLES, card1.size());
        assertEquals(4, card1.getFirst());
        assertNull(card1.getLast());

        var card2 = history.load().get("card2");
        assertEquals(GpuHistory.SAMPLES, card2.size());
        assertNull(card2.getFirst());
        assertEquals(40, card2.getLast());

        history.record(List.of(gpu("card2", 10)));
        assertFalse(history.load().containsKey("card1"));
    }

    @Test
    void keepsTheHotspotTemperatureElseTheEdge() {
        var history = new GpuHistory(new GpuService(Path.of("missing")));
        history.record(List.of(gpu("card1", 10, 61.6, 92.4)));
        history.record(List.of(gpu("card1", 20, 61.6, null)));
        history.record(List.of(gpu("card1", 30, null, null)));

        var temps = history.temperature().get("card1");
        var hotspot = temps.get(GpuHistory.SAMPLES - 3);
        assertEquals(new GpuHistory.Temperature(92, true), hotspot);
        assertEquals("warm", hotspot.getLevel());
        assertEquals("hotspot 92 °C", hotspot.getLabel());
        var edge = temps.get(GpuHistory.SAMPLES - 2);
        assertEquals(new GpuHistory.Temperature(62, false), edge);
        assertEquals("cool", edge.getLevel());
        assertNull(temps.getLast());
        assertEquals(30, history.load().get("card1").getLast());
    }

    @Test
    void levelsAndHeightsOfTemperatures() {
        assertEquals("cool", new GpuHistory.Temperature(89, true).getLevel());
        assertEquals("warm", new GpuHistory.Temperature(100, true).getLevel());
        assertEquals("hot", new GpuHistory.Temperature(101, true).getLevel());
        assertEquals("warm", new GpuHistory.Temperature(70, false).getLevel());
        assertEquals("hot", new GpuHistory.Temperature(86, false).getLevel());
        assertEquals(100, new GpuHistory.Temperature(120, true).getHeight());
        assertEquals(50, new GpuHistory.Temperature(55, true).getHeight());
    }
}
