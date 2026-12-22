package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.service.ModelManagedService;
import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.domain.modelmanager.StorageSpace;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationId;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationKind;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationView;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.stream.Stream;

final class ModelQueue {

    private static final Duration HANDOVER_WAIT = Duration.ofSeconds(90);
    private static final Duration SPACE_FRESH = Duration.ofSeconds(45);
    private static final int KEPT_PROBLEM_LINES = 20;
    private static final TaskResult NOT_RUN = new TaskResult(-1, false);

    private final LlmServiceId service;
    private final ModelManagedServices services;
    private final Executor executor;
    private final Clock clock;
    private final Deque<ModelOperation> waiting = new ArrayDeque<>();
    private final List<ModelOperation> failed = new ArrayList<>();
    private Optional<ModelOperation> current = Optional.empty();
    private boolean working;
    private boolean executing;
    private boolean paused;
    private boolean closed;
    private boolean listWanted;
    private boolean listing;
    private List<String> listingProblem = List.of();
    private boolean measuring;
    private List<InstalledModel> installed = List.of();
    private Set<String> loaded = Set.of();
    private Optional<StorageSpace> space = Optional.empty();
    private Instant measuredAt = Instant.EPOCH;

    ModelQueue(LlmServiceId service, ModelManagedServices services, Executor executor, Clock clock) {
        this.service = Objects.requireNonNull(service, "service");
        this.services = Objects.requireNonNull(services, "services");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    synchronized void refresh() {
        listWanted = true;
        startWorking();
    }

    synchronized ModelOperationId add(ModelOperationKind kind, String model, UserName by) {
        ModelOperation operation = new ModelOperation(new ModelOperationId(UUID.randomUUID().toString()), kind, model, by);
        waiting.addLast(operation);
        startWorking();
        return operation.id();
    }

    synchronized boolean isQueued(ModelOperationKind kind, String model) {
        return Stream.concat(current.stream(), waiting.stream()).anyMatch(operation -> operation.is(kind, model));
    }

    synchronized List<InstalledModel> installed() {
        return installed;
    }

    synchronized Set<String> loaded() {
        return loaded;
    }

    synchronized Optional<StorageSpace> space() {
        return space;
    }

    synchronized List<String> listingProblem() {
        return listingProblem;
    }

    synchronized boolean isListing() {
        return listing || listWanted;
    }

    synchronized List<ModelOperationView> operations() {
        return Stream.of(current.stream(), waiting.stream(), failed.stream()).flatMap(operations -> operations)
                .map(ModelOperation::view).toList();
    }

    synchronized void cancel(ModelOperationId id) {
        waiting.removeIf(operation -> operation.id().equals(id));
        current.filter(operation -> operation.id().equals(id)).ifPresent(this::cancelCurrent);
        startWorking();
    }

    synchronized void dismiss(ModelOperationId id) {
        failed.removeIf(operation -> operation.id().equals(id));
    }

    synchronized void cancelAll() {
        waiting.clear();
        current.ifPresent(this::cancelCurrent);
    }

    synchronized void close() {
        closed = true;
        cancelAll();
        notifyAll();
    }

    synchronized void pause() {
        paused = true;
        current.ifPresent(ModelOperation::handOver);
        awaitIdle();
    }

    synchronized void resume() {
        paused = false;
        startWorking();
    }

    synchronized void measureIfStale() {
        boolean installing = current.isPresent() && executing;
        if (!installing || measuring || clock.instant().isBefore(measuredAt.plus(SPACE_FRESH))) {
            return;
        }
        measuring = true;
        executor.execute(this::measureAside);
    }

    private void cancelCurrent(ModelOperation operation) {
        operation.cancel();
        if (!executing) {
            current = Optional.empty();
        }
    }

    private void awaitIdle() {
        long deadline = System.nanoTime() + HANDOVER_WAIT.toNanos();
        long remaining = HANDOVER_WAIT.toMillis();
        try {
            while (working && remaining > 0) {
                wait(remaining);
                remaining = Duration.ofNanos(deadline - System.nanoTime()).toMillis();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void startWorking() {
        boolean hasWork = current.isPresent() || !waiting.isEmpty() || listWanted;
        if (!working && !paused && !closed && hasWork) {
            working = true;
            executor.execute(this::work);
        }
    }

    private void work() {
        Optional<Runnable> step = nextStep();
        while (step.isPresent()) {
            step.get().run();
            step = nextStep();
        }
    }

    private synchronized Optional<Runnable> nextStep() {
        if (!paused && !closed) {
            if (current.isEmpty() && !waiting.isEmpty()) {
                current = Optional.of(waiting.removeFirst());
            }
            if (current.isPresent()) {
                ModelOperation operation = current.get();
                return Optional.of(() -> perform(operation));
            }
            if (listWanted) {
                listWanted = false;
                listing = true;
                return Optional.of(this::list);
            }
        }
        working = false;
        notifyAll();
        return Optional.empty();
    }

    private void perform(ModelOperation operation) {
        Optional<ModelManagedService> found = services.find(service);
        if (found.isEmpty()) {
            finish(operation, NOT_RUN, List.of("The service has no model manager any more"));
            return;
        }
        ModelManagedService managed = found.get();
        CommandSite site = managed.site();
        if (!startExecuting(operation, site)) {
            return;
        }
        ModelManagement management = managed.management();
        try {
            TaskResult result = managed.run(site, operation.command(management, managed.config(), site),
                    line -> operation.read(line, management));
            finish(operation, result, List.of("exit code " + result.exitCode()));
        } catch (RuntimeException e) {
            finish(operation, NOT_RUN, List.of(String.valueOf(e.getMessage())));
        }
    }

    private synchronized boolean startExecuting(ModelOperation operation, CommandSite site) {
        if (paused || closed || operation.isCancelled()) {
            if (operation.isCancelled()) {
                current = Optional.empty();
            }
            return false;
        }
        executing = true;
        operation.runningAt(site);
        return true;
    }

    private synchronized void finish(ModelOperation operation, TaskResult result, List<String> problem) {
        executing = false;
        listWanted = true;
        if (operation.isHandingOver() && !operation.isCancelled() && !closed) {
            return;
        }
        current = Optional.empty();
        if (!operation.isCancelled() && !result.succeeded()) {
            operation.failed(problem);
            failed.add(operation);
        }
    }

    private void list() {
        try {
            services.find(service).ifPresent(this::list);
        } catch (RuntimeException e) {
            listingFailed(List.of(String.valueOf(e.getMessage())));
        } finally {
            listed();
        }
    }

    private void list(ModelManagedService managed) {
        CommandSite site = managed.site();
        ModelManagement management = managed.management();
        List<String> output = new ArrayList<>();
        TaskResult result = managed.run(site, management.listCommand(managed.config(), site), collecting(output));
        if (result.succeeded()) {
            listed(management.installedModels(String.join("\n", output)), loadedIn(managed, site));
        } else if (!result.cancelled()) {
            listingFailed(lastLines(output, result));
        }
        measure(managed, site);
    }

    private List<String> lastLines(List<String> output, TaskResult result) {
        List<String> last = new ArrayList<>(output.subList(Math.max(0, output.size() - KEPT_PROBLEM_LINES), output.size()));
        last.add("exit code " + result.exitCode());
        return last;
    }

    private Set<String> loadedIn(ModelManagedService managed, CommandSite site) {
        if (site != CommandSite.SERVICE) {
            return Set.of();
        }
        try {
            return managed.connection().map(managed.management()::loadedModels).orElse(Set.of());
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    private void measureAside() {
        try {
            services.find(service).ifPresent(managed -> measure(managed, managed.site()));
        } catch (RuntimeException spaceKeptAsItWas) {
            measured();
        } finally {
            measured();
        }
    }

    private void measure(ModelManagedService managed, CommandSite site) {
        StorageMeasurement measurement = new StorageMeasurement(managed.management().storagePath());
        List<String> output = new ArrayList<>();
        TaskResult result = managed.run(site, measurement.command(), collecting(output));
        if (result.succeeded()) {
            measurement.space(output).ifPresent(this::measured);
        }
    }

    private Predicate<String> collecting(List<String> output) {
        return line -> {
            output.add(line);
            return isActive();
        };
    }

    private synchronized boolean isActive() {
        return !paused && !closed;
    }

    private synchronized void listingFailed(List<String> problem) {
        listingProblem = List.copyOf(problem);
    }

    private synchronized void listed(List<InstalledModel> models, Set<String> loadedModels) {
        listingProblem = List.of();
        installed = List.copyOf(models);
        loaded = Set.copyOf(loadedModels);
    }

    private synchronized void listed() {
        listing = false;
    }

    private synchronized void measured(StorageSpace measured) {
        space = Optional.of(measured);
        measuredAt = clock.instant();
    }

    private synchronized void measured() {
        measuring = false;
    }
}
