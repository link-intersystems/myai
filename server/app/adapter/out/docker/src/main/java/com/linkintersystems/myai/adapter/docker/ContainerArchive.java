package com.linkintersystems.myai.adapter.docker;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.dockerjava.transport.DockerHttpClient;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.port.out.container.ContainerPathNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

final class ContainerArchive {

    private static final String STAT_HEADER = "X-Docker-Container-Path-Stat";
    private static final int OK = 200;
    private static final int NOT_FOUND = 404;
    private static final int MAX_LINKS = 8;

    private final DockerHttpClient http;
    private final String containerId;

    ContainerArchive(DockerHttpClient http, String containerId) {
        this.http = Objects.requireNonNull(http, "http");
        this.containerId = Objects.requireNonNull(containerId, "containerId");
    }

    ArchiveResponse openFollowingLinks(ContainerPath path) {
        ContainerPath current = Objects.requireNonNull(path, "path");
        for (int hop = 0; hop <= MAX_LINKS; hop++) {
            ArchiveResponse response = open(current);
            if (!response.stat().isSymlink()) {
                return response;
            }
            response.close();
            current = current.parent().resolve(response.stat().linkTarget());
        }
        throw new ContainerPathNotFoundException(path);
    }

    private ArchiveResponse open(ContainerPath path) {
        DockerHttpClient.Request request = DockerHttpClient.Request.builder()
                .method(DockerHttpClient.Request.Method.GET)
                .path("/containers/" + containerId + "/archive?path=" + URLEncoder.encode(path.value(), StandardCharsets.UTF_8))
                .build();
        DockerHttpClient.Response response = http.execute(request);
        if (response.getStatusCode() == NOT_FOUND) {
            response.close();
            throw new ContainerPathNotFoundException(path);
        }
        if (response.getStatusCode() != OK) {
            response.close();
            throw new ContainerRuntimeException("Docker: reading " + path + " answered " + response.getStatusCode(), null);
        }
        return new ArchiveResponse(response, statOf(response, path));
    }

    private ArchiveStat statOf(DockerHttpClient.Response response, ContainerPath path) {
        String header = response.getHeader(STAT_HEADER);
        if (header == null) {
            response.close();
            throw new ContainerRuntimeException("Docker: no file details for " + path, null);
        }
        try {
            return new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    .readValue(Base64.getDecoder().decode(header), ArchiveStat.class);
        } catch (IOException | IllegalArgumentException e) {
            response.close();
            throw new ContainerRuntimeException("Docker: unreadable file details for " + path, e);
        }
    }
}
