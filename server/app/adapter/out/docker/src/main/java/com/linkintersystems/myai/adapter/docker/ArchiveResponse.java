package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.transport.DockerHttpClient;
import java.io.InputStream;
import java.util.Objects;

final class ArchiveResponse implements AutoCloseable {

    private final DockerHttpClient.Response response;
    private final ArchiveStat stat;

    ArchiveResponse(DockerHttpClient.Response response, ArchiveStat stat) {
        this.response = Objects.requireNonNull(response, "response");
        this.stat = Objects.requireNonNull(stat, "stat");
    }

    ArchiveStat stat() {
        return stat;
    }

    InputStream tar() {
        return response.getBody();
    }

    @Override
    public void close() {
        response.close();
    }
}
