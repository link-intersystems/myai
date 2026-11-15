package com.linkintersystems.myai.adapter.sysfs;

import java.util.Optional;

interface GpuNameSource {

    Optional<String> nameOf(PciDevice gpu);
}
