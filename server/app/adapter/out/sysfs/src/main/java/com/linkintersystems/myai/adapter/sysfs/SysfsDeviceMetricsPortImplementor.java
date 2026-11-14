package com.linkintersystems.myai.adapter.sysfs;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.port.out.device.DeviceMetricsPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public final class SysfsDeviceMetricsPortImplementor implements DeviceMetricsPort {

    private static final String DISPLAY_CLASS_PREFIX = "0x03";

    private final Path sysRoot;
    private final Path procRoot;

    public SysfsDeviceMetricsPortImplementor(Path sysRoot, Path procRoot) {
        this.sysRoot = Objects.requireNonNull(sysRoot, "sysRoot");
        this.procRoot = Objects.requireNonNull(procRoot, "procRoot");
    }

    @Override
    public List<DeviceMetrics> read() {
        SysfsFiles files = new SysfsFiles();
        Stream<DeviceMetrics> gpus = files.list(sysRoot.resolve("bus/pci/devices")).stream()
                .filter(device -> files.read(device.resolve("class")).filter(type -> type.startsWith(DISPLAY_CLASS_PREFIX)).isPresent())
                .map(device -> gpu(device, files));
        return Stream.concat(gpus, Stream.of(cpu(files))).toList();
    }

    private DeviceMetrics gpu(Path device, SysfsFiles files) {
        Optional<Path> hwmon = files.list(device.resolve("hwmon")).stream().findFirst();
        return new DeviceMetrics(new LlmDeviceId(device.getFileName().toString()),
                number(files, device.resolve("gpu_busy_percent")).map(Long::intValue),
                number(files, device.resolve("mem_info_vram_used")), number(files, device.resolve("mem_info_vram_total")),
                hwmon.flatMap(dir -> number(files, dir.resolve("temp1_input"))).map(milli -> milli / 1000.0),
                hwmon.flatMap(dir -> number(files, dir.resolve("power1_average")).or(() -> number(files, dir.resolve("power1_input"))))
                        .map(this::watts),
                hwmon.flatMap(dir -> number(files, dir.resolve("power1_cap"))).map(this::watts));
    }

    private double watts(long microwatts) {
        return microwatts / 1_000_000.0;
    }

    private DeviceMetrics cpu(SysfsFiles files) {
        ProcMemory memory = new ProcMemory(files.read(procRoot.resolve("meminfo")).orElse(""));
        return new DeviceMetrics(LlmDeviceId.CPU, load(files), memory.used(), memory.total(), cpuTemperature(files), Optional.empty());
    }

    private Optional<Integer> load(SysfsFiles files) {
        long cores = files.read(procRoot.resolve("cpuinfo")).orElse("").lines().filter(line -> line.startsWith("processor")).count();
        return files.read(procRoot.resolve("loadavg"))
                .map(text -> text.split("\\s+")[0])
                .flatMap(this::decimal)
                .filter(average -> cores > 0)
                .map(average -> (int) Math.min(100, Math.round(100 * average / cores)));
    }

    private Optional<Double> cpuTemperature(SysfsFiles files) {
        return files.list(sysRoot.resolve("class/hwmon")).stream()
                .filter(dir -> files.read(dir.resolve("name")).filter(name -> name.equals("k10temp") || name.equals("coretemp")).isPresent())
                .findFirst()
                .flatMap(dir -> number(files, dir.resolve("temp1_input")))
                .map(milli -> milli / 1000.0);
    }

    private Optional<Long> number(SysfsFiles files, Path file) {
        return files.read(file).flatMap(text -> {
            try {
                return Optional.of(Long.parseLong(text));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        });
    }

    private Optional<Double> decimal(String text) {
        try {
            return Optional.of(Double.parseDouble(text));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
