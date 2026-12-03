package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class GpuClock {

    private static final long HERTZ_PER_MEGAHERTZ = 1_000_000;
    private static final Pattern LEVEL = Pattern.compile("\\d+:\\s*(\\d+)\\s*Mhz\\s*(\\*)?", Pattern.CASE_INSENSITIVE);

    private final SysfsFiles files;
    private final SysfsNumbers numbers;

    GpuClock(SysfsFiles files) {
        this.files = Objects.requireNonNull(files, "files");
        this.numbers = new SysfsNumbers(files);
    }

    Optional<Integer> megahertz(Path device, Optional<Path> hwmon) {
        return hwmon.flatMap(this::measured).or(() -> currentLevel(device));
    }

    Optional<Integer> maxMegahertz(Path device) {
        return levels(device).flatMap(level -> megahertz(level).stream()).max(Integer::compare);
    }

    private Optional<Integer> measured(Path hwmon) {
        return numbers.read(hwmon.resolve("freq1_input")).map(hertz -> (int) Math.round((double) hertz / HERTZ_PER_MEGAHERTZ));
    }

    private Optional<Integer> currentLevel(Path device) {
        return levels(device).filter(level -> level.group(2) != null).findFirst().flatMap(this::megahertz);
    }

    private Stream<Matcher> levels(Path device) {
        return files.read(device.resolve("pp_dpm_sclk")).stream().flatMap(String::lines).map(LEVEL::matcher).filter(Matcher::find);
    }

    private Optional<Integer> megahertz(Matcher level) {
        return numbers.parse(level.group(1)).map(Long::intValue);
    }
}
