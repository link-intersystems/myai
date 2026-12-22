package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.InstalledModelNames;
import com.linkintersystems.myai.application.service.ModelManagedService;
import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.port.in.modelmanager.InstalledModelView;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerUnavailableException;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerView;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationId;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationKind;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationOutcome;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class ModelManagerPortImplementor implements ModelManagerPort, InstalledModelNames {

    private static final String SELECTED = "selected; choose another model first";

    private final ModelManagedServices services;
    private final ModelManagerSwitchRepositoryPort switches;
    private final ModelQueues queues;
    private final ModelRoutes routes;

    public ModelManagerPortImplementor(ModelManagedServices services, ModelManagerSwitchRepositoryPort switches,
            ModelQueues queues, RouterSettingsRepositoryPort routerSettings, RoutingStrategyTypes strategyTypes) {
        this.services = Objects.requireNonNull(services, "services");
        this.switches = Objects.requireNonNull(switches, "switches");
        this.queues = Objects.requireNonNull(queues, "queues");
        this.routes = new ModelRoutes(Objects.requireNonNull(routerSettings, "routerSettings"),
                Objects.requireNonNull(strategyTypes, "strategyTypes"));
    }

    @Override
    public boolean isAvailable(LlmServiceId service) {
        return available(service).isPresent();
    }

    @Override
    public ModelManagerView open(LlmServiceId service) {
        ModelManagedService managed = require(service);
        queues.of(service).refresh();
        return view(managed);
    }

    @Override
    public ModelManagerView status(LlmServiceId service) {
        ModelManagedService managed = require(service);
        queues.of(service).measureIfStale();
        return view(managed);
    }

    @Override
    public List<String> installedModels(LlmServiceId service) {
        if (available(service).isEmpty()) {
            return List.of();
        }
        return queues.existing(service).map(ModelQueue::installed).orElse(List.of()).stream()
                .filter(InstalledModel::complete).map(InstalledModel::name).toList();
    }

    @Override
    public ModelOperationOutcome install(LlmServiceId service, String model, UserName by) {
        ModelManagedService managed = require(service);
        String name = Objects.requireNonNull(model, "model").strip();
        Objects.requireNonNull(by, "by");
        ModelQueue queue = queues.of(service);
        Optional<String> refusal = managed.management().invalidModelName(name)
                .or(() -> alreadyInstalled(queue, name))
                .or(() -> alreadyQueued(queue, ModelOperationKind.INSTALL, name));
        return refusal.<ModelOperationOutcome>map(ModelOperationOutcome.Refused::new)
                .orElseGet(() -> new ModelOperationOutcome.Queued(queue.add(ModelOperationKind.INSTALL, name, by)));
    }

    @Override
    public ModelOperationOutcome remove(LlmServiceId service, String model, boolean confirmed, UserName by) {
        ModelManagedService managed = require(service);
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(by, "by");
        ModelQueue queue = queues.of(service);
        Optional<String> refusal = selected(managed, model).or(() -> alreadyQueued(queue, ModelOperationKind.REMOVE, model));
        if (refusal.isPresent()) {
            return new ModelOperationOutcome.Refused(refusal.get());
        }
        boolean loaded = loadedModels(managed).contains(model);
        List<String> using = routes.using(managed.service(), model);
        if (!confirmed && (loaded || !using.isEmpty())) {
            return new ModelOperationOutcome.NeedsConfirmation(loaded, using);
        }
        return new ModelOperationOutcome.Queued(queue.add(ModelOperationKind.REMOVE, model, by));
    }

    @Override
    public void cancel(LlmServiceId service, ModelOperationId operation) {
        Objects.requireNonNull(operation, "operation");
        require(service);
        queues.existing(service).ifPresent(queue -> queue.cancel(operation));
    }

    @Override
    public void dismiss(LlmServiceId service, ModelOperationId operation) {
        Objects.requireNonNull(operation, "operation");
        require(service);
        queues.existing(service).ifPresent(queue -> queue.dismiss(operation));
    }

    private Optional<ModelManagedService> available(LlmServiceId service) {
        Objects.requireNonNull(service, "service");
        return switches.load().isOn(service) ? services.find(service) : Optional.empty();
    }

    private ModelManagedService require(LlmServiceId service) {
        return available(service).orElseThrow(() -> new ModelManagerUnavailableException(service));
    }

    private Optional<String> alreadyInstalled(ModelQueue queue, String model) {
        return queue.installed().stream().filter(installed -> installed.complete() && installed.name().equals(model))
                .findFirst().map(installed -> "Already installed.");
    }

    private Optional<String> alreadyQueued(ModelQueue queue, ModelOperationKind kind, String model) {
        return queue.isQueued(kind, model) ? Optional.of("Already queued.") : Optional.empty();
    }

    private Optional<String> selected(ModelManagedService managed, String model) {
        return managed.management().selectedModel(managed.config()).filter(model::equals).map(selected -> SELECTED);
    }

    private Set<String> loadedModels(ModelManagedService managed) {
        if (managed.site() != CommandSite.SERVICE) {
            return Set.of();
        }
        try {
            return managed.connection().map(managed.management()::loadedModels).orElse(Set.of());
        } catch (RuntimeException e) {
            return queues.of(managed.service().id()).loaded();
        }
    }

    private ModelManagerView view(ModelManagedService managed) {
        ModelQueue queue = queues.of(managed.service().id());
        ModelManagement management = managed.management();
        Optional<String> selected = management.selectedModel(managed.config());
        Set<String> loaded = queue.loaded();
        List<InstalledModelView> models = queue.installed().stream()
                .map(model -> new InstalledModelView(model.name(), model.sizeBytes(), model.complete(),
                        selected.filter(model.name()::equals).isPresent(), loaded.contains(model.name())))
                .toList();
        return new ModelManagerView(managed.site() == CommandSite.SERVICE, queue.isListing(), queue.space(), models,
                management.suggestedModels(managed.config()), queue.operations(), queue.listingProblem());
    }
}
