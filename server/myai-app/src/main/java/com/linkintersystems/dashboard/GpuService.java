package com.linkintersystems.dashboard;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the metrics of the GPUs the kernel's amdgpu driver exposes in sysfs ({@code myai.gpu-sysfs}, default
 * {@code /sys/class/drm}): for each {@code cardN} with VRAM, its load ({@code gpu_busy_percent}), VRAM
 * ({@code mem_info_vram_used} / {@code _total}) and, from its hwmon, temperatures and power. In Docker, {@code /sys}
 * is the host's, read-only, so this needs no extra mount. A metric the driver does not report is null.
 */
@Service
public class GpuService {
    private static final Pattern CARD = Pattern.compile("card([0-9]+)");

    private final Path sysfs;

    public GpuService(@Value("${myai.gpu-sysfs:/sys/class/drm}") Path sysfs) {
        this.sysfs = sysfs;
    }

    /** Where the GPUs are looked for, for the page to say so when it finds none. */
    public Path sysfs() {
        return sysfs;
    }

    /** The GPUs ordered by card number. */
    public List<Gpu> gpus() {
        if (!Files.isDirectory(sysfs)) return List.of();
        try (Stream<Path> cards = Files.list(sysfs)) {
            return cards.filter(card -> CARD.matcher(card.getFileName().toString()).matches())
                    .filter(card -> Files.exists(card.resolve("device/mem_info_vram_total")))
                    .sorted(Comparator.comparingInt(card -> Integer.parseInt(card.getFileName().toString().substring(4))))
                    .map(this::gpu)
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private Gpu gpu(Path card) {
        var device = card.resolve("device");
        var hwmon = hwmon(device);
        Double edge = null, junction = null, memory = null;
        Double power = null, cap = null;
        if (hwmon.isPresent()) {
            var dir = hwmon.get();
            for (var i = 1; i <= 8; i++) {
                var value = number(dir.resolve("temp" + i + "_input"));
                if (value == null) continue;
                var label = text(dir.resolve("temp" + i + "_label")).orElse(i == 1 ? "edge" : "");
                switch (label) {
                    case "edge" -> edge = value / 1000.0;
                    case "junction" -> junction = value / 1000.0;
                    case "mem" -> memory = value / 1000.0;
                    default -> { }
                }
            }
            // Newer kernels report power1_input, older ones power1_average; both in microwatts.
            var microwatts = Optional.ofNullable(number(dir.resolve("power1_input")))
                    .orElse(number(dir.resolve("power1_average")));
            power = microwatts == null ? null : microwatts / 1e6;
            var capMicrowatts = number(dir.resolve("power1_cap"));
            cap = capMicrowatts == null ? null : capMicrowatts / 1e6;
        }
        var busy = number(device.resolve("gpu_busy_percent"));
        return new Gpu(card.getFileName().toString(), pciSlot(device), text(device.resolve("product_name")).orElse(null),
                busy == null ? null : busy.intValue(),
                number(device.resolve("mem_info_vram_used")), number(device.resolve("mem_info_vram_total")),
                edge, junction, memory, power, cap);
    }

    private static Optional<Path> hwmon(Path device) {
        var dir = device.resolve("hwmon");
        if (!Files.isDirectory(dir)) return Optional.empty();
        try (Stream<Path> entries = Files.list(dir)) {
            return entries.filter(Files::isDirectory).sorted().findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** The PCI address the device links to, e.g. 0000:03:00.0. */
    private static String pciSlot(Path device) {
        try {
            var name = device.toRealPath().getFileName().toString();
            return name.contains(":") ? name : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static Optional<String> text(Path file) {
        try {
            var value = Files.readString(file).strip();
            return value.isEmpty() ? Optional.empty() : Optional.of(value);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Long number(Path file) {
        return text(file).map(value -> {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                return null;
            }
        }).orElse(null);
    }

    /**
     * One GPU: {@code card} its DRM name (card1), {@code pciSlot} its PCI address, {@code product} the name the
     * driver reports (often none on Radeon cards), {@code busyPercent} its load, VRAM in bytes, temperatures in °C,
     * power and its cap in watts.
     */
    public record Gpu(String card, String pciSlot, String product, Integer busyPercent, Long vramUsed,
                      Long vramTotal, Double edgeTemp, Double junctionTemp, Double memoryTemp, Double powerWatts,
                      Double powerCapWatts) {
        private static final double GIB = 1024.0 * 1024 * 1024;

        public String getVramLabel() {
            if (vramUsed == null || vramTotal == null) return "–";
            return String.format(Locale.ROOT, "%.1f / %.1f GiB", vramUsed / GIB, vramTotal / GIB);
        }

        /** VRAM in use, 0 to 100. */
        public Integer getVramPercent() {
            if (vramUsed == null || vramTotal == null || vramTotal == 0) return null;
            return (int) Math.round(100.0 * vramUsed / vramTotal);
        }

        /** The temperatures it reports, edge first, then hotspot and memory, for the page to show with icons. */
        public List<Temperature> getTemperatures() {
            var temps = new ArrayList<Temperature>();
            if (edgeTemp != null) temps.add(new Temperature("edge", edgeTemp));
            if (junctionTemp != null) temps.add(new Temperature("hotspot", junctionTemp));
            if (memoryTemp != null) temps.add(new Temperature("memory", memoryTemp));
            return temps;
        }

        public String getPowerLabel() {
            if (powerWatts == null) return "–";
            return powerCapWatts == null ? String.format(Locale.ROOT, "%.0f W", powerWatts)
                    : String.format(Locale.ROOT, "%.0f / %.0f W", powerWatts, powerCapWatts);
        }
    }

    /** One temperature: {@code sensor} edge, hotspot or memory, in °C. */
    public record Temperature(String sensor, double celsius) {
        public String getLabel() {
            return String.format(Locale.ROOT, "%.0f °C", celsius);
        }
    }
}
