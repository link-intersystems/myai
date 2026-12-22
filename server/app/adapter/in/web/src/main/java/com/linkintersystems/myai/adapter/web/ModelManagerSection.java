package com.linkintersystems.myai.adapter.web;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ModelManagerSection(String serviceId, boolean supported, boolean on, boolean admin, boolean running,
        boolean listing, boolean live, Optional<String> space, boolean low, Optional<String> otherData,
        List<Segment> segments, List<Entry> models, List<Suggestion> suggestions, List<Operation> operations,
        Optional<String> message, Optional<Confirmation> confirmation, List<String> listingProblem) {

    public ModelManagerSection {
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(space, "space");
        Objects.requireNonNull(otherData, "otherData");
        segments = List.copyOf(Objects.requireNonNull(segments, "segments"));
        models = List.copyOf(Objects.requireNonNull(models, "models"));
        suggestions = List.copyOf(Objects.requireNonNull(suggestions, "suggestions"));
        operations = List.copyOf(Objects.requireNonNull(operations, "operations"));
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(confirmation, "confirmation");
        listingProblem = List.copyOf(Objects.requireNonNull(listingProblem, "listingProblem"));
    }

    public record Segment(String model, String size, double widthPercent, int hue) {
    }

    public record Entry(String name, String size, int hue, boolean complete, boolean selected, boolean loaded,
            boolean busy) {
    }

    public record Suggestion(String name, String mark) {
    }

    public record Operation(String id, String kind, String model, String state, boolean waiting, boolean failed,
            Optional<Double> percent, String text, String detail, String startedBy, List<String> lastLines) {
    }

    public record Confirmation(String model, boolean loaded, List<String> routes) {
    }
}
