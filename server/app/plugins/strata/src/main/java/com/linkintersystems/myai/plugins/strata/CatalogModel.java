package com.linkintersystems.myai.plugins.strata;

import java.util.Objects;

public record CatalogModel(String family, String model, String label) {

    public CatalogModel {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(label, "label");
    }

    public String key() {
        return family + "/" + model;
    }
}
