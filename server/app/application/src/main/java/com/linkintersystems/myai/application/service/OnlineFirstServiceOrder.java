package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.Comparator;
import java.util.List;

public final class OnlineFirstServiceOrder implements Comparator<LlmServiceSummary> {

    private static final List<LlmServiceState> STATES = List.of(LlmServiceState.RUNNING, LlmServiceState.STARTING,
            LlmServiceState.STOPPED, LlmServiceState.NOT_MANAGED, LlmServiceState.DEACTIVATED);

    private final Comparator<LlmServiceSummary> order = Comparator
            .comparingInt((LlmServiceSummary service) -> STATES.indexOf(service.status().state()))
            .thenComparing(service -> service.name().value(), String.CASE_INSENSITIVE_ORDER);

    @Override
    public int compare(LlmServiceSummary first, LlmServiceSummary second) {
        return order.compare(first, second);
    }
}
