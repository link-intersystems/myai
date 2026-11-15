package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.exception.DockerClientException;
import com.linkintersystems.myai.plugin.api.ImageBuildContext;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import com.linkintersystems.myai.port.out.container.ImageBuildFailedException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.Set;

final class ContextImageBuild {

    private final DockerClient docker;

    ContextImageBuild(DockerClient docker) {
        this.docker = Objects.requireNonNull(docker, "docker");
    }

    void build(String image, ImageBuildContext context) {
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(context, "context");
        try (InputStream tar = context.open()) {
            docker.buildImageCmd(tar).withTags(Set.of(image)).withRemove(true).start().awaitImageId();
        } catch (DockerClientException e) {
            throw new ImageBuildFailedException(image, e.getMessage(), e);
        } catch (IOException e) {
            throw new ContainerRuntimeException("Cannot read the build context of image " + image, e);
        }
    }
}
