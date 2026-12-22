package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.ModelProgress;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class StrataInstallProgress {

    private static final Pattern STEP = Pattern.compile("=== Step (\\d+): (.+?) ===");
    private static final Pattern DOWNLOAD = Pattern.compile("\\s*(\\S.*?): +([\\d.]+) / ([\\d.]+) GB \\((\\d+)%\\)");
    private static final double STEPS = 7;
    private static final int DOWNLOAD_STEP = 5;
    private static final double PERCENT = 100;

    Optional<ModelProgress> of(String line) {
        Matcher step = STEP.matcher(line);
        if (step.find()) {
            int number = Integer.parseInt(step.group(1));
            return Optional.of(new ModelProgress(clamped((number - 1) / STEPS), "step " + number + ": " + step.group(2)));
        }
        Matcher download = DOWNLOAD.matcher(line);
        if (download.matches()) {
            double done = Integer.parseInt(download.group(4)) / PERCENT;
            return Optional.of(new ModelProgress(clamped((DOWNLOAD_STEP - 1 + done) / STEPS),
                    download.group(1) + ": " + download.group(2) + " / " + download.group(3) + " GB"));
        }
        return Optional.empty();
    }

    private double clamped(double fraction) {
        return Math.max(0, Math.min(1, fraction));
    }
}
