package com.linkintersystems.myai.adapter.web;

import java.util.Objects;

record LifecycleOrigin(String from) {

    private static final String DASHBOARD = "dashboard";
    private static final String SERVICES = "services";

    LifecycleOrigin {
        Objects.requireNonNull(from, "from");
        from = DASHBOARD.equals(from) || SERVICES.equals(from) ? from : "";
    }

    String page(String serviceId) {
        return switch (from) {
            case DASHBOARD -> "/";
            case SERVICES -> "/services";
            default -> "/services/" + serviceId;
        };
    }
}
