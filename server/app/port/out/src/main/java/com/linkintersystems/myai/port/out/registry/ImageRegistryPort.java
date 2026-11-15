package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import java.util.List;

public interface ImageRegistryPort {

    List<RegistryTag> tags(ImageRepository repository);

    ImageDigest digest(ImageRepository repository, String tag);
}
