package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public class ContainerRuntimePortMock implements ContainerRuntimePort {

    private final Map<String, ManagedContainer> containers = new LinkedHashMap<>();
    private final Map<String, ContainerSpec> specs = new LinkedHashMap<>();
    private final Map<String, List<LlmServiceHostName>> hostNames = new LinkedHashMap<>();
    private final List<String> logs = new ArrayList<>();
    private final Map<LlmServiceId, Set<ImageDigest>> registryDigests = new LinkedHashMap<>();
    private final Map<LlmServiceId, Optional<RegistryCredential>> pullCredentials = new LinkedHashMap<>();
    private final Map<LlmServiceId, List<ContainerSpec>> tasks = new LinkedHashMap<>();
    private List<String> taskLogs = List.of();
    private int taskExitCode;
    private boolean pullRejected;
    private Optional<String> buildFailure = Optional.empty();
    private final Map<LlmServiceId, List<TaskNetwork>> taskNetworks = new LinkedHashMap<>();
    private final Map<LlmServiceId, List<List<String>>> execs = new LinkedHashMap<>();
    private Optional<CommandAnswer> commandAnswer = Optional.empty();
    private int removedTasks;
    private int created;

    @Override
    public synchronized List<ManagedContainer> containers() {
        return List.copyOf(containers.values());
    }

    @Override
    public synchronized ManagedContainer create(LlmServiceId service, List<LlmServiceHostName> hostNames,
            String fingerprint, ContainerSpec spec, Optional<RegistryCredential> pullCredential) {
        pullCredentials.put(service, pullCredential);
        if (pullRejected) {
            throw new ImagePullRejectedException(spec.image(), new RegistryHost(new ImageReference(spec.image()).repository()), null);
        }
        if (buildFailure.isPresent() && spec.buildContext().isPresent()) {
            throw new ImageBuildFailedException(spec.image(), buildFailure.get(), null);
        }
        if (containers.values().stream().anyMatch(container -> container.service().equals(service))) {
            throw new IllegalStateException("A container for " + service + " exists");
        }
        String id = "c" + ++created;
        ManagedContainer container = new ManagedContainer(id, service, fingerprint, spec.stopTimeout(),
                URI.create("http://" + id + ":" + spec.apiPort()), ContainerState.STOPPED);
        containers.put(container.containerId(), container);
        specs.put(container.containerId(), spec);
        this.hostNames.put(container.containerId(), List.copyOf(hostNames));
        return container;
    }

    @Override
    public synchronized void start(ManagedContainer container) {
        replace(container, ContainerState.RUNNING);
    }

    @Override
    public synchronized void stop(ManagedContainer container) {
        replace(container, ContainerState.STOPPED);
    }

    @Override
    public synchronized void remove(ManagedContainer container) {
        containers.remove(existing(container).containerId());
        specs.remove(container.containerId());
    }

    @Override
    public void followLogs(ManagedContainer container, int tail, Predicate<String> lines) {
        existing(container);
        List<String> all = List.copyOf(logs);
        for (String line : all.subList(Math.max(0, all.size() - tail), all.size())) {
            if (!lines.test(line)) {
                return;
            }
        }
    }

    @Override
    public synchronized Set<ImageDigest> registryDigests(ManagedContainer container) {
        return registryDigests.getOrDefault(container.service(), Set.of());
    }

    @Override
    public TaskResult runTask(LlmServiceId service, ContainerSpec task, Optional<RegistryCredential> pullCredential,
            TaskNetwork network, Predicate<String> lines) {
        List<String> taskLines = recordTask(service, task, pullCredential, network);
        Optional<CommandAnswer> answer = commandAnswer();
        if (answer.isPresent()) {
            return answer.get().run(service, Site.TASK, task.entrypoint(), lines);
        }
        for (String line : taskLines) {
            if (!lines.test(line)) {
                return new TaskResult(137, true);
            }
        }
        return new TaskResult(taskExitCode(), false);
    }

    @Override
    public TaskResult exec(ManagedContainer container, List<String> command, Predicate<String> lines) {
        ManagedContainer running = running(container);
        recordExec(running.service(), command);
        return commandAnswer().orElseThrow(() -> new IllegalStateException("No command answer set"))
                .run(running.service(), Site.EXEC, command, lines);
    }

    @Override
    public synchronized void removeTasks() {
        removedTasks++;
    }

    public synchronized int removedTasks() {
        return removedTasks;
    }

    public synchronized void answerCommands(CommandAnswer answer) {
        commandAnswer = Optional.of(answer);
    }

    public synchronized List<List<String>> execsOf(LlmServiceId service) {
        return List.copyOf(execs.getOrDefault(service, List.of()));
    }

    public synchronized List<TaskNetwork> taskNetworksOf(LlmServiceId service) {
        return List.copyOf(taskNetworks.getOrDefault(service, List.of()));
    }

    private synchronized ManagedContainer running(ManagedContainer container) {
        ManagedContainer existing = existing(container);
        if (!existing.isRunning()) {
            throw new ContainerRuntimeException("Container " + container.containerId() + " is not running", null);
        }
        return existing;
    }

    private synchronized Optional<CommandAnswer> commandAnswer() {
        return commandAnswer;
    }

    private synchronized void recordExec(LlmServiceId service, List<String> command) {
        execs.computeIfAbsent(service, ignored -> new ArrayList<>()).add(List.copyOf(command));
    }

    public synchronized void answerTasks(int exitCode, List<String> logLines) {
        taskExitCode = exitCode;
        taskLogs = List.copyOf(logLines);
    }

    public synchronized List<ContainerSpec> tasksOf(LlmServiceId service) {
        return List.copyOf(tasks.getOrDefault(service, List.of()));
    }

    private synchronized List<String> recordTask(LlmServiceId service, ContainerSpec task,
            Optional<RegistryCredential> pullCredential, TaskNetwork network) {
        tasks.computeIfAbsent(service, ignored -> new ArrayList<>()).add(task);
        taskNetworks.computeIfAbsent(service, ignored -> new ArrayList<>()).add(network);
        pullCredentials.put(service, pullCredential);
        return taskLogs;
    }

    private synchronized int taskExitCode() {
        return taskExitCode;
    }

    public synchronized void putRegistryDigest(LlmServiceId service, ImageDigest digest) {
        registryDigests.put(service, Set.of(digest));
    }

    public synchronized Optional<ManagedContainer> containerOf(LlmServiceId service) {
        return containers.values().stream().filter(container -> container.service().equals(service)).findFirst();
    }

    public synchronized ContainerSpec specOf(ManagedContainer container) {
        return specs.get(container.containerId());
    }

    public synchronized List<LlmServiceHostName> hostNamesOf(ManagedContainer container) {
        return hostNames.get(container.containerId());
    }

    public synchronized int createdContainers() {
        return created;
    }

    public synchronized void putLog(String line) {
        logs.add(line);
    }

    private void replace(ManagedContainer container, ContainerState state) {
        ManagedContainer existing = existing(container);
        containers.put(existing.containerId(), new ManagedContainer(existing.containerId(), existing.service(),
                existing.fingerprint(), existing.stopTimeout(), existing.address(), state));
    }

    private ManagedContainer existing(ManagedContainer container) {
        ManagedContainer existing = containers.get(container.containerId());
        if (existing == null) {
            throw new IllegalStateException("No container " + container.containerId());
        }
        return existing;
    }

    public synchronized void rejectPulls(boolean rejected) {
        pullRejected = rejected;
    }

    public synchronized void failBuilds(String reason) {
        buildFailure = Optional.of(reason);
    }

    public synchronized Optional<RegistryCredential> pullCredentialOf(LlmServiceId service) {
        return pullCredentials.getOrDefault(service, Optional.empty());
    }

    public enum Site {
        EXEC,
        TASK
    }

    public interface CommandAnswer {

        TaskResult run(LlmServiceId service, Site site, List<String> command, Predicate<String> lines);
    }
}
