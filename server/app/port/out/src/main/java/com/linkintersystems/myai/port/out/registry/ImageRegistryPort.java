package com.linkintersystems.myai.port.out.registry;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageRepository;
import com.linkintersystems.myai.domain.image.RegistryTag;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import java.util.List;
import java.util.Optional;

public interface ImageRegistryPort {

    List<RegistryTag> tags(ImageRepository repository, Optional<RegistryCredential> credential);

    ImageDigest digest(ImageRepository repository, String tag, Optional<RegistryCredential> credential);
}
