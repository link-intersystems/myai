package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

final class FakeModelStorage implements ContainerRuntimePortMock.CommandAnswer {

    private static final long MODEL_BYTES = 4096;

    private final Map<String, Boolean> models = new LinkedHashMap<>();
    private final List<String> commands = new ArrayList<>();
    private final AtomicInteger active = new AtomicInteger();
    private final AtomicInteger mostActive = new AtomicInteger();
    private volatile CountDownLatch gate = new CountDownLatch(0);
    private volatile int failingExitCode;
    private volatile boolean failingLists;

    @Override
    public TaskResult run(LlmServiceId service, ContainerRuntimePortMock.Site site, List<String> command,
            Predicate<String> lines) {
        if (command.getFirst().equals("sh")) {
            return measured(lines);
        }
        mostActive.accumulateAndGet(active.incrementAndGet(), Math::max);
        try {
            record(site + " " + String.join(" ", command));
            return switch (command.getFirst()) {
                case "list" -> listed(lines);
                case "install" -> installed(command.get(1), lines);
                default -> removed(command.get(1));
            };
        } finally {
            active.decrementAndGet();
        }
    }

    synchronized void put(String model, boolean complete) {
        models.put(model, complete);
    }

    synchronized boolean has(String model) {
        return models.getOrDefault(model, false);
    }

    synchronized List<String> commands() {
        return List.copyOf(commands);
    }

    void holdInstalls() {
        gate = new CountDownLatch(1);
    }

    void releaseInstalls() {
        gate.countDown();
    }

    void failInstalls(int exitCode) {
        failingExitCode = exitCode;
    }

    int mostCommandsAtOnce() {
        return mostActive.get();
    }

    private synchronized void record(String command) {
        commands.add(command);
    }

    void failLists() {
        failingLists = true;
    }

    private TaskResult listed(Predicate<String> lines) {
        if (failingLists) {
            lines.test("connection refused");
            return new TaskResult(1, false);
        }
        Map<String, Boolean> listed;
        synchronized (this) {
            listed = Map.copyOf(models);
        }
        listed.forEach((model, complete) -> lines.test(model + " " + MODEL_BYTES + " " + complete));
        return new TaskResult(0, false);
    }

    private TaskResult installed(String model, Predicate<String> lines) {
        if (failingExitCode != 0) {
            lines.test("error: no space left on device");
            return new TaskResult(failingExitCode, false);
        }
        put(model, false);
        while (gate.getCount() > 0) {
            if (!lines.test("progress 0.5")) {
                return new TaskResult(143, true);
            }
            pause();
        }
        if (!lines.test("progress 1.0")) {
            return new TaskResult(143, true);
        }
        put(model, true);
        return new TaskResult(0, false);
    }

    private synchronized TaskResult removed(String model) {
        models.remove(model);
        return new TaskResult(0, false);
    }

    private TaskResult measured(Predicate<String> lines) {
        lines.test("/dev/nvme0n1p2 1000 600 400 60% /models");
        lines.test("100\t/models");
        return new TaskResult(0, false);
    }

    private void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
