package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageUpdateFailure;
import com.linkintersystems.myai.port.out.registry.ImageRegistryException;
import com.linkintersystems.myai.port.out.registry.RegistryLoginRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryRateLimitedException;
import com.linkintersystems.myai.port.out.registry.RegistryRejectedException;
import com.linkintersystems.myai.port.out.registry.RegistryTimeoutException;
import com.linkintersystems.myai.port.out.registry.RegistryUnreachableException;
import java.time.Instant;
import java.util.Optional;

final class ImageUpdateFailures {

    ImageUpdateFailure of(ImageRegistryException failure, Instant at) {
        return switch (failure) {
            case RegistryTimeoutException timeout -> new ImageUpdateFailure("The registry did not answer in time", at, Optional.empty());
            case RegistryUnreachableException unreachable -> new ImageUpdateFailure("The registry could not be reached", at, Optional.empty());
            case RegistryRateLimitedException limited -> new ImageUpdateFailure("The registry is rate-limiting requests", at, limited.retryAt());
            case RegistryLoginRejectedException rejected ->
                    new ImageUpdateFailure("The registry " + rejected.registry() + " rejected the registry credential", at, Optional.empty(), true);
            case RegistryRejectedException rejected ->
                    new ImageUpdateFailure("The registry answered with status " + rejected.status(), at, Optional.empty());
        };
    }
}
