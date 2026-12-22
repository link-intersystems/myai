package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationId;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationKind;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationState;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationView;
import com.linkintersystems.myai.port.in.modelmanager.OperationSite;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ModelOperation {

    private static final int KEPT_LINES = 20;

    private final ModelOperationId id;
    private final ModelOperationKind kind;
    private final String model;
    private final UserName startedBy;
    private final Deque<String> lastLines = new ArrayDeque<>();
    private ModelOperationState state = ModelOperationState.WAITING;
    private Optional<CommandSite> site = Optional.empty();
    private Optional<ModelProgress> progress = Optional.empty();
    private boolean cancelled;

    ModelOperation(ModelOperationId id, ModelOperationKind kind, String model, UserName startedBy) {
        this.id = Objects.requireNonNull(id, "id");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.model = Objects.requireNonNull(model, "model");
        this.startedBy = Objects.requireNonNull(startedBy, "startedBy");
    }

    ModelOperationId id() {
        return id;
    }

    boolean is(ModelOperationKind kind, String model) {
        return this.kind == kind && this.model.equals(model);
    }

    List<String> command(ModelManagement management, LlmServiceConfig config, CommandSite site) {
        return switch (kind) {
            case INSTALL -> management.installCommand(config, site, model);
            case REMOVE -> management.removeCommand(config, site, model);
        };
    }

    synchronized void runningAt(CommandSite site) {
        this.site = Optional.of(site);
        state = ModelOperationState.RUNNING;
        lastLines.clear();
    }

    synchronized boolean read(String line, ModelManagement management) {
        lastLines.addLast(line);
        if (lastLines.size() > KEPT_LINES) {
            lastLines.removeFirst();
        }
        if (kind == ModelOperationKind.INSTALL) {
            management.installProgress(line).ifPresent(read -> progress = Optional.of(read));
        }
        return isWanted();
    }

    synchronized void handOver() {
        if (state == ModelOperationState.RUNNING) {
            state = ModelOperationState.HANDING_OVER;
        }
    }

    synchronized boolean isHandingOver() {
        return state == ModelOperationState.HANDING_OVER;
    }

    synchronized void cancel() {
        cancelled = true;
    }

    synchronized boolean isCancelled() {
        return cancelled;
    }

    synchronized void failed(List<String> reason) {
        reason.forEach(lastLines::addLast);
        state = ModelOperationState.FAILED;
    }

    synchronized ModelOperationView view() {
        return new ModelOperationView(id, kind, model, state, site.map(this::operationSite),
                progress.map(ModelProgress::fraction), stateText(), progress.map(ModelProgress::text).orElse(""),
                startedBy.value(), List.copyOf(lastLines));
    }

    private boolean isWanted() {
        return !cancelled && state == ModelOperationState.RUNNING;
    }

    private String stateText() {
        return switch (state) {
            case WAITING -> "waiting";
            case HANDING_OVER -> "handing over…";
            case FAILED -> "failed";
            case RUNNING -> site.filter(CommandSite.SERVICE::equals).isPresent() ? "running in the service (exec)"
                    : "running in a task container";
        };
    }

    private OperationSite operationSite(CommandSite site) {
        return switch (site) {
            case SERVICE -> OperationSite.SERVICE;
            case TASK_CONTAINER -> OperationSite.TASK_CONTAINER;
        };
    }
}
