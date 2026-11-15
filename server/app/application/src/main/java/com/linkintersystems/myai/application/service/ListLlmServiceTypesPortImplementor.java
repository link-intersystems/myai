package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceTypeView;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ListLlmServiceTypesPortImplementor implements ListLlmServiceTypesPort {

    private final LlmServiceTypes types;

    public ListLlmServiceTypesPortImplementor(LlmServiceTypes types) {
        this.types = Objects.requireNonNull(types, "types");
    }

    @Override
    public List<LlmServiceTypeView> types() {
        return types.all().stream()
                .map(type -> new LlmServiceTypeView(type.id(), type.type().displayName()))
                .sorted(Comparator.comparing(LlmServiceTypeView::displayName))
                .toList();
    }
}
