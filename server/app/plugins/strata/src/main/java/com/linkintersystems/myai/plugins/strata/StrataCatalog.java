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
            new CatalogModel("swift", "IQ3_XXS", "Swift 1.5 IQ3_XXS"),
            new CatalogModel("swift", "IQ2_XS", "Swift 1.5 IQ2_XS"),
            new CatalogModel("coder", "IQ1_M", "Qwen3.8-Flash-Next Coder IQ1_M"),
            new CatalogModel("unsloth", "UD-IQ1_M", "Qwen3.8-Flash-Next (Unsloth) UD-IQ1_M"),
            new CatalogModel("unsloth", "UD-Q2_0", "Qwen3.8-Flash-Next (Unsloth) UD-Q2_0"),
            new CatalogModel("unsloth", "UD-IQ2_XS", "Qwen3.8-Flash-Next (Unsloth) UD-IQ2_XS"),
            new CatalogModel("unsloth", "UD-Q2_K_XL", "Qwen3.8-Flash-Next (Unsloth) UD-Q2_K_XL"),
            new CatalogModel("unsloth", "UD-IQ3_XXS", "Qwen3.8-Flash-Next (Unsloth) UD-IQ3_XXS"),
            new CatalogModel("unsloth", "UD-Q3_K_XL", "Qwen3.8-Flash-Next (Unsloth) UD-Q3_K_XL"),
            new CatalogModel("unsloth", "UD-IQ4_XS", "Qwen3.8-Flash-Next (Unsloth) UD-IQ4_XS"),
            new CatalogModel("unsloth", "UD-Q4_K_XL", "Qwen3.8-Flash-Next (Unsloth) UD-Q4_K_XL"),
            new CatalogModel("unsloth", "UD-Q5_K_XL", "Qwen3.8-Flash-Next (Unsloth) UD-Q5_K_XL"),
            new CatalogModel("unsloth", "UD-Q6_K_XL", "Qwen3.8-Flash-Next (Unsloth) UD-Q6_K_XL"),
            new CatalogModel("unsloth", "Q8_0", "Qwen3.8-Flash-Next (Unsloth) Q8_0"),
            new CatalogModel("gyro", "Gyro-S", "Qwen3.8-Flash-Next (Gyro) Gyro-S"),
            new CatalogModel("gyro", "Gyro-M", "Qwen3.8-Flash-Next (Gyro) Gyro-M"),
            new CatalogModel("qwen36", "UD-Q4_K_XL", "Qwen3.6-35B-A3B UD-Q4_K_XL"),
            new CatalogModel("qwen36", "UD-Q6_K_XL", "Qwen3.6-35B-A3B UD-Q6_K_XL"),
            new CatalogModel("qwen36", "Q8_0", "Qwen3.6-35B-A3B Q8_0"),
            new CatalogModel("ornith", "Q4_K_M", "Ornith-1.5-35B-A3B Q4_K_M"),
            new CatalogModel("ornith", "Q5_K_M", "Ornith-1.5-35B-A3B Q5_K_M"),
            new CatalogModel("ornith", "Q6_K", "Ornith-1.5-35B-A3B Q6_K"),
            new CatalogModel("ornith", "Q8_0", "Ornith-1.5-35B-A3B Q8_0"),
            new CatalogModel("qwen4-35b-a3b", "Compact", "Qwen4-35B-A3B Compact"),
            new CatalogModel("qwen4-35b-a3b", "Balanced", "Qwen4-35B-A3B Balanced"),
            new CatalogModel("qwen4-35b-a3b", "Ultra", "Qwen4-35B-A3B Ultra"),
            new CatalogModel("qwen4-35b-a3b", "UD-Q4_K_XL", "Qwen4-35B-A3B UD-Q4_K_XL"),
            new CatalogModel("qwen4-35b-a3b", "UD-IQ4_XS", "Qwen4-35B-A3B UD-IQ4_XS"),
            new CatalogModel("qwen4-35b-a3b", "UD-IQ3_XXS", "Qwen4-35B-A3B UD-IQ3_XXS"),
            new CatalogModel("qwen4-35b-a3b", "UD-Q5_K_XL", "Qwen4-35B-A3B UD-Q5_K_XL"),
            new CatalogModel("qwen4-35b-a3b", "UD-Q6_K_XL", "Qwen4-35B-A3B UD-Q6_K_XL"),
            new CatalogModel("qwen4-35b-a3b", "UD-Q8_K_XL", "Qwen4-35B-A3B UD-Q8_K_XL"),
            new CatalogModel("qwen4-35b-a3b", "GSQ-RCO-IQ2_S", "Qwen4-35B-A3B GSQ-RCO-IQ2_S"),
            new CatalogModel("qwen4-35b-a3b", "GSQ-RCO-IQ3_XXS", "Qwen4-35B-A3B GSQ-RCO-IQ3_XXS"),
            new CatalogModel("qwen4-35b-a3b", "GSQ-RCO-IQ3_S", "Qwen4-35B-A3B GSQ-RCO-IQ3_S"),
            new CatalogModel("inkling-2-mini", "SQ-20", "Inkling-2-Mini SQ-20"),
            new CatalogModel("inkling-2-mini", "SQ-15", "Inkling-2-Mini SQ-15"),
            new CatalogModel("inkling-2-mini", "SQ-10", "Inkling-2-Mini SQ-10"),
            new CatalogModel("inkling-2-mini", "GSQ-RCO-IQ3_S", "Inkling-2-Mini GSQ-RCO-IQ3_S"),
            new CatalogModel("inkling-2-mini", "UD-Q4_K_XL", "Inkling-2-Mini UD-Q4_K_XL"),
            new CatalogModel("hy4-flash", "SQ-128", "Tencent Hy4-Flash SQ-128"),
            new CatalogModel("hy4-flash", "SQ-96", "Tencent Hy4-Flash SQ-96"),
            new CatalogModel("hy4-flash", "SQ-64", "Tencent Hy4-Flash SQ-64"),
            new CatalogModel("ling-3.2-air", "SQ-96", "Ling-3.2-Air SQ-96"));

    List<String> keys() {
        return MODELS.stream().map(CatalogModel::key).toList();
    }

    Optional<CatalogModel> find(String key) {
        return MODELS.stream().filter(model -> model.key().equals(key)).findFirst();
    }
}
