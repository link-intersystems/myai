package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

final class PciIds implements GpuNameSource {

    private static final String ENTRY_SEPARATOR = "  ";
    private static final String DEVICE_INDENT = "\t";
    private static final String SUBSYSTEM_INDENT = "\t\t";
    private static final String COMMENT = "#";

    private final Path file;
    private final SysfsFiles files;

    PciIds(Path file, SysfsFiles files) {
        this.file = Objects.requireNonNull(file, "file");
        this.files = Objects.requireNonNull(files, "files");
    }

    @Override
    public Optional<String> nameOf(PciDevice gpu) {
        return gpu.hexAttribute("vendor")
                .flatMap(vendor -> gpu.hexAttribute("device").flatMap(device -> nameOf(lowerCase(vendor), lowerCase(device))));
    }

    private Optional<String> nameOf(String vendor, String device) {
        String vendorEntry = vendor + ENTRY_SEPARATOR;
        String deviceEntry = DEVICE_INDENT + device + ENTRY_SEPARATOR;
        return files.search(file, lines -> devicesOfVendor(lines, vendorEntry)
                .filter(line -> line.startsWith(deviceEntry))
                .map(line -> marketingName(line.substring(deviceEntry.length()).strip()))
                .findFirst());
    }

    private Stream<String> devicesOfVendor(Stream<String> lines, String vendorEntry) {
        return lines.dropWhile(line -> !line.startsWith(vendorEntry))
                .skip(1)
                .takeWhile(line -> line.startsWith(DEVICE_INDENT) || line.startsWith(COMMENT) || line.isBlank())
                .filter(line -> !line.startsWith(SUBSYSTEM_INDENT));
    }

    private String marketingName(String deviceName) {
        int open = deviceName.lastIndexOf('[');
        int close = deviceName.lastIndexOf(']');
        return open >= 0 && close > open + 1 ? deviceName.substring(open + 1, close) : deviceName;
    }

    private String lowerCase(String hex) {
        return hex.toLowerCase(Locale.ROOT);
    }
}
