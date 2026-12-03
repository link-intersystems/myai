package com.linkintersystems.myai.adapter.sysfs;

import com.linkintersystems.myai.domain.device.ThrottleReason;
import com.linkintersystems.myai.domain.device.Throttling;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GpuThrottling {

    private static final double POWER_LIMIT_SHARE = 0.97;
    private static final Pattern TEMPERATURE_INPUT = Pattern.compile("temp(\\d+)_input");

    private final SysfsFiles files;
    private final SysfsNumbers numbers;

    GpuThrottling(SysfsFiles files) {
        this.files = Objects.requireNonNull(files, "files");
        this.numbers = new SysfsNumbers(files);
    }

    Optional<Throttling> of(Optional<Path> hwmon) {
        return hwmon.flatMap(this::read);
    }

    private Optional<Throttling> read(Path hwmon) {
        Optional<Boolean> powerLimited = powerLimited(hwmon);
        Optional<Boolean> thermalLimited = thermalLimited(hwmon);
        if (powerLimited.isEmpty() && thermalLimited.isEmpty()) {
            return Optional.empty();
        }
        Set<ThrottleReason> reasons = EnumSet.noneOf(ThrottleReason.class);
        powerLimited.filter(Boolean::booleanValue).ifPresent(limited -> reasons.add(ThrottleReason.POWER_LIMIT));
        thermalLimited.filter(Boolean::booleanValue).ifPresent(limited -> reasons.add(ThrottleReason.THERMAL_LIMIT));
        return Optional.of(new Throttling(reasons));
    }

    private Optional<Boolean> powerLimited(Path hwmon) {
        Optional<Long> power = numbers.read(hwmon.resolve("power1_average")).or(() -> numbers.read(hwmon.resolve("power1_input")));
        Optional<Long> cap = numbers.read(hwmon.resolve("power1_cap")).filter(watts -> watts > 0);
        return power.flatMap(used -> cap.map(limit -> used >= POWER_LIMIT_SHARE * limit));
    }

    private Optional<Boolean> thermalLimited(Path hwmon) {
        List<Boolean> sensors = files.list(hwmon).stream()
                .map(file -> TEMPERATURE_INPUT.matcher(file.getFileName().toString()))
                .filter(Matcher::matches)
                .flatMap(input -> atCriticalTemperature(hwmon, input.group(1)).stream())
                .toList();
        return sensors.isEmpty() ? Optional.empty() : Optional.of(sensors.contains(true));
    }

    private Optional<Boolean> atCriticalTemperature(Path hwmon, String sensor) {
        Optional<Long> temperature = numbers.read(hwmon.resolve("temp" + sensor + "_input"));
        Optional<Long> critical = numbers.read(hwmon.resolve("temp" + sensor + "_crit")).filter(limit -> limit > 0);
        return temperature.flatMap(current -> critical.map(limit -> current >= limit));
    }
}
