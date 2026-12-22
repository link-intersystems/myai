package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.modelmanager.StorageSpace;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ModelManagerView(boolean running, boolean listing, Optional<StorageSpace> space,
        List<InstalledModelView> models, List<String> suggestions, List<ModelOperationView> operations, List<String> listingProblem) {

    public ModelManagerView {
        Objects.requireNonNull(space, "space");
        models = List.copyOf(Objects.requireNonNull(models, "models"));
        suggestions = List.copyOf(Objects.requireNonNull(suggestions, "suggestions"));
        operations = List.copyOf(Objects.requireNonNull(operations, "operations"));
        listingProblem = List.copyOf(Objects.requireNonNull(listingProblem, "listingProblem"));
    }

    public boolean busy() {
        return listing || operations.stream().anyMatch(operation -> operation.state() != ModelOperationState.FAILED);
    }

    public Optional<InstalledModelView> model(String name) {
        return models.stream().filter(model -> model.name().equals(name)).findFirst();
    }
}
