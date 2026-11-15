package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.port.in.service.LlmServiceRunReport;
import com.linkintersystems.myai.port.in.service.LlmServiceSuspensionPort;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

final class LlmServicesBoundToMyai implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(LlmServicesBoundToMyai.class);

    private final LlmServiceSuspensionPort suspension;
    private final boolean safeStart;
    private volatile boolean running;

    LlmServicesBoundToMyai(LlmServiceSuspensionPort suspension, boolean safeStart) {
        this.suspension = Objects.requireNonNull(suspension, "suspension");
        this.safeStart = safeStart;
    }

    @Override
    public void start() {
        running = true;
        if (safeStart) {
            LOG.warn("Safe start (myai.safe-start): the LLM services that ran before are not started");
            return;
        }
        log("Started", "start", suspension.resume());
    }

    @Override
    public void stop() {
        log("Stopped", "stop", suspension.suspend());
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void log(String done, String action, LlmServiceRunReport report) {
        report.succeeded().forEach(service -> LOG.info("{} LLM service {}", done, service));
        report.failed().forEach(failure -> LOG.warn("Could not {} LLM service {}: {}", action, failure.service(), failure.reason()));
    }
}
