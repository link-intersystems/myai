package com.linkintersystems.dashboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GpuServiceTest {

    @TempDir
    Path sysfs;

    private void write(String path, String value) throws Exception {
        var file = sysfs.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, value + "\n");
    }

    @Test
    void readsLoadVramTemperaturesAndPowerOfEachCardWithVram() throws Exception {
        write("card10/device/mem_info_vram_total", "34359738368");
        write("card10/device/mem_info_vram_used", "17179869184");
        write("card10/device/gpu_busy_percent", "87");
        write("card10/device/hwmon/hwmon3/temp1_label", "edge");
        write("card10/device/hwmon/hwmon3/temp1_input", "61000");
        write("card10/device/hwmon/hwmon3/temp2_label", "junction");
        write("card10/device/hwmon/hwmon3/temp2_input", "74500");
        write("card10/device/hwmon/hwmon3/power1_average", "251000000");
        write("card10/device/hwmon/hwmon3/power1_cap", "300000000");
        write("card2/device/mem_info_vram_total", "34359738368");
        write("card2/device/hwmon/hwmon1/power1_input", "15000000");
        // Connectors and cards without VRAM are no GPUs.
        write("card2-DP-1/status", "disconnected");
        write("card3/device/vendor", "0x1002");

        var gpus = new GpuService(sysfs).gpus();

        assertEquals(2, gpus.size());
        var idle = gpus.get(0);
        assertEquals("card2", idle.card());
        assertNull(idle.busyPercent());
        assertEquals("15 W", idle.getPowerLabel());
        assertEquals("–", idle.getVramLabel());
        assertTrue(idle.getTemperatures().isEmpty());

        var busy = gpus.get(1);
        assertEquals("card10", busy.card());
        assertEquals(87, busy.busyPercent());
        assertEquals("16.0 / 32.0 GiB", busy.getVramLabel());
        assertEquals(50, busy.getVramPercent());
        assertEquals(java.util.List.of(new GpuService.Temperature("edge", 61), new GpuService.Temperature("hotspot", 74.5)),
                busy.getTemperatures());
        assertEquals("75 °C", busy.getTemperatures().get(1).getLabel());
        assertEquals("251 / 300 W", busy.getPowerLabel());
    }

    @Test
    void findsNothingWithoutSysfs() {
        assertTrue(new GpuService(sysfs.resolve("missing")).gpus().isEmpty());
    }
}
