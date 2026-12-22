package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.modelmanager.StorageSpace;
import com.linkintersystems.myai.port.in.modelmanager.InstalledModelView;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerView;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationState;
import com.linkintersystems.myai.port.in.modelmanager.ModelOperationView;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

final class ModelManagerSections {

    private static final double MIN_SEGMENT_PERCENT = 1.5;
    private static final int HUE_STEP = 70;
    private static final int FIRST_HUE = 140;
    private static final int FULL_CIRCLE = 360;

    private final String serviceId;
    private final boolean admin;

    ModelManagerSections(String serviceId, boolean admin) {
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId");
        this.admin = admin;
    }

    ModelManagerSection unsupported() {
        return switchedOff(false);
    }

    ModelManagerSection switchedOff(boolean supported) {
        return new ModelManagerSection(serviceId, supported, false, admin, false, false, false, Optional.empty(), false,
                Optional.empty(), List.of(), List.of(), List.of(), List.of(), Optional.empty(), Optional.empty(), List.of());
    }

    ModelManagerSection of(ModelManagerView view, Optional<String> message,
            Optional<ModelManagerSection.Confirmation> confirmation) {
        List<InstalledModelView> models = view.models();
        return new ModelManagerSection(serviceId, true, true, admin, view.running(), view.listing(), view.busy(),
                view.space().map(this::spaceText), view.space().filter(StorageSpace::isLow).isPresent(),
                view.space().filter(space -> space.otherBytes() > 0).map(space -> "other data " + size(space.otherBytes())),
                segments(models, view.space()), entries(view), suggestions(view), operations(view.operations()),
                message, confirmation, view.listingProblem());
    }

    private String spaceText(StorageSpace space) {
        return size(space.freeBytes()) + " free of " + size(space.totalBytes());
    }

    private List<ModelManagerSection.Segment> segments(List<InstalledModelView> models, Optional<StorageSpace> space) {
        long listed = models.stream().mapToLong(InstalledModelView::sizeBytes).sum();
        long storage = space.map(StorageSpace::storageBytes).filter(bytes -> bytes > 0).orElse(listed);
        long free = space.map(StorageSpace::freeBytes).orElse(0L);
        double scale = listed > storage && listed > 0 ? (double) storage / listed : 1;
        double whole = Math.max(1, storage + free);
        return IntStream.range(0, models.size()).mapToObj(index -> {
            InstalledModelView model = models.get(index);
            double percent = Math.max(MIN_SEGMENT_PERCENT, 100 * model.sizeBytes() * scale / whole);
            return new ModelManagerSection.Segment(model.name(), size(model.sizeBytes()), percent, hue(index));
        }).toList();
    }

    private List<ModelManagerSection.Entry> entries(ModelManagerView view) {
        List<InstalledModelView> models = view.models();
        return IntStream.range(0, models.size()).mapToObj(index -> {
            InstalledModelView model = models.get(index);
            boolean busy = view.operations().stream().anyMatch(operation -> operation.model().equals(model.name())
                    && operation.state() != ModelOperationState.FAILED);
            return new ModelManagerSection.Entry(model.name(), size(model.sizeBytes()), hue(index), model.complete(),
                    model.selected(), model.loaded(), busy);
        }).toList();
    }

    private List<ModelManagerSection.Suggestion> suggestions(ModelManagerView view) {
        return view.suggestions().stream().map(name -> new ModelManagerSection.Suggestion(name,
                view.model(name).map(model -> model.complete() ? "✓ installed" : "incomplete").orElse(""))).toList();
    }

    private List<ModelManagerSection.Operation> operations(List<ModelOperationView> operations) {
        return operations.stream().map(operation -> new ModelManagerSection.Operation(operation.id().value(),
                operation.kind().name().toLowerCase(Locale.ROOT), operation.model(),
                operation.state().name().toLowerCase(Locale.ROOT), operation.state() == ModelOperationState.WAITING,
                operation.state() == ModelOperationState.FAILED, operation.fraction().map(fraction -> fraction * 100),
                operation.text(), operation.detail(), operation.startedBy(), operation.lastLines())).toList();
    }

    private int hue(int index) {
        return (FIRST_HUE + index * HUE_STEP) % FULL_CIRCLE;
    }

    private String size(long bytes) {
        return new FileSize(bytes).text();
    }
}
