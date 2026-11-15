package com.linkintersystems.myai.adapter.sysfs;

import java.util.Optional;

final class ProductNameFile implements GpuNameSource {

    @Override
    public Optional<String> nameOf(PciDevice gpu) {
        return gpu.attribute("product_name");
    }
}
