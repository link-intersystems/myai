package com.linkintersystems.myai.adapter.sysfs;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SysfsDeviceMetricsPortImplementorIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void readsLoadVramTemperatureAndPowerOfEveryGpuAndTheCpu() throws IOException {
        Path gpu = Files.createDirectories(root.resolve("sys/bus/pci/devices/0000:03:00.0"));
        write(gpu.resolve("class"), "0x030000");
        write(gpu.resolve("gpu_busy_percent"), "97");
        write(gpu.resolve("mem_info_vram_used"), "32212254720");
        write(gpu.resolve("mem_info_vram_total"), "34359738368");
        Path hwmon = Files.createDirectories(gpu.resolve("hwmon/hwmon3"));
        write(hwmon.resolve("temp1_input"), "71000");
        write(hwmon.resolve("power1_average"), "280000000");
        write(hwmon.resolve("power1_cap"), "300000000");
        Path k10temp = Files.createDirectories(root.resolve("sys/class/hwmon/hwmon1"));
        write(k10temp.resolve("name"), "k10temp");
        write(k10temp.resolve("temp1_input"), "55500");
        Files.createDirectories(root.resolve("proc"));
        write(root.resolve("proc/cpuinfo"), "processor\t: 0\nprocessor\t: 1\nprocessor\t: 2\nprocessor\t: 3\n");
        write(root.resolve("proc/loadavg"), "2.00 1.50 1.00 3/400 1234");
        write(root.resolve("proc/meminfo"), "MemTotal:       65536000 kB\nMemFree:  1 kB\nMemAvailable:   16384000 kB\n");

        List<DeviceMetrics> metrics = new SysfsDeviceMetricsPortImplementor(root.resolve("sys"), root.resolve("proc")).read();

        assertThat(metrics).containsExactly(
                new DeviceMetrics(new LlmDeviceId("0000:03:00.0"), Optional.of(97), Optional.of(32212254720L), Optional.of(34359738368L),
                        Optional.of(71.0), Optional.of(280.0), Optional.of(300.0)),
                new DeviceMetrics(LlmDeviceId.CPU, Optional.of(50), Optional.of(49152000L * 1024), Optional.of(65536000L * 1024),
                        Optional.of(55.5), Optional.empty()));
    }

    @Test
    void leavesOutWhatTheKernelDoesNotReport() throws IOException {
        Path gpu = Files.createDirectories(root.resolve("sys/bus/pci/devices/0000:7a:00.0"));
        write(gpu.resolve("class"), "0x038000");

        assertThat(new SysfsDeviceMetricsPortImplementor(root.resolve("sys"), root.resolve("proc")).read()).containsExactly(
                new DeviceMetrics(new LlmDeviceId("0000:7a:00.0"), Optional.empty(), Optional.empty(), Optional.empty(),
                        Optional.empty(), Optional.empty()),
                new DeviceMetrics(LlmDeviceId.CPU, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                        Optional.empty()));
    }

    private void write(Path file, String content) throws IOException {
        Files.writeString(file, content + "\n");
    }
}
