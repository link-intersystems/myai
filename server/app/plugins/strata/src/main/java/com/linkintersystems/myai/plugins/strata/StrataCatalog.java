package com.linkintersystems.myai.plugins.strata;

import java.util.List;
import java.util.Optional;

final class StrataCatalog {

    private static final List<CatalogModel> MODELS = List.of(
            new CatalogModel("qwen", "IQ3_S", "Qwen3.8-Flash-Next IQ3_S (best)"),
            new CatalogModel("qwen", "IQ3_XXS", "Qwen3.8-Flash-Next IQ3_XXS"),
            new CatalogModel("qwen", "IQ2_XS", "Qwen3.8-Flash-Next IQ2_XS"),
            new CatalogModel("qwen", "Q2_0", "Qwen3.8-Flash-Next Q2_0 (fastest)"),
            new CatalogModel("swift", "IQ3_S", "Swift 1.5 IQ3_S"),
            new CatalogModel("swift", "IQ2_XS", "Swift 1.5 IQ2_XS"),
            new CatalogModel("coder", "IQ1_M", "Qwen3.8-Flash-Next Coder IQ1_M"));

    List<String> keys() {
        return MODELS.stream().map(CatalogModel::key).toList();
    }

    Optional<CatalogModel> find(String key) {
        return MODELS.stream().filter(model -> model.key().equals(key)).findFirst();
    }
}
