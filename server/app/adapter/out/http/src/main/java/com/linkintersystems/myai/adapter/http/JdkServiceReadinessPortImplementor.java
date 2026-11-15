package com.linkintersystems.myai.adapter.http;

import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;

public final class JdkServiceReadinessPortImplementor implements ServiceReadinessPort {

    private static final int FIRST_SERVER_ERROR = 500;

    private final Duration timeout;

    public JdkServiceReadinessPortImplementor(Duration timeout) {
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    @Override
    public boolean answers(URI address) {
        Objects.requireNonNull(address, "address");
        HttpRequest request = HttpRequest.newBuilder(address).timeout(timeout).GET().build();
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build()) {
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() < FIRST_SERVER_ERROR;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
