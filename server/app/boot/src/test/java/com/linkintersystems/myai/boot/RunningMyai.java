package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

final class RunningMyai implements AutoCloseable {

    private final ConfigurableApplicationContext context;

    RunningMyai(Path root) {
        this(root, new ContainerRuntimePortMock());
    }

    RunningMyai(Path root, ContainerRuntimePortMock containers) {
        this(root, containers, new ServiceHttpPortMock());
    }

    RunningMyai(Path root, ContainerRuntimePortMock containers, ServiceHttpPortMock http) {
        this(root, containers, http, new ForwardingPortMock());
    }

    RunningMyai(Path root, ContainerRuntimePortMock containers, ServiceHttpPortMock http, ForwardingPortMock forwarding) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(forwarding, "forwarding");
        Objects.requireNonNull(containers, "containers");
        Objects.requireNonNull(http, "http");
        this.context = new SpringApplicationBuilder(MyaiApplication.class)
                .initializers(context -> {
                    context.getBeanFactory().registerSingleton("containerRuntimePortMock", containers);
                    context.getBeanFactory().registerSingleton("serviceHttpPortMock", http);
                    context.getBeanFactory().registerSingleton("forwardingPortMock", forwarding);
                })
                .properties("server.port=0",
                        "myai.plugins.directory=" + root.resolve("plugins"),
                        "myai.plugins.bundled-directory=" + root.resolve("bundled"),
                        "myai.data-dir=" + root.resolve("data"),
                        "myai.devices.sys-root=" + root.resolve("sys"),
                        "myai.devices.proc-root=" + root.resolve("proc"),
                        "myai.devices.amdgpu-ids=" + root.resolve("share/libdrm/amdgpu.ids"),
                        "myai.devices.pci-ids=" + root.resolve("share/misc/pci.ids"))
                .run();
    }

    <T> T bean(Class<T> type) {
        return context.getBean(type);
    }

    HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return send(request(path).GET().build());
    }

    HttpResponse<String> post(String path, Map<String, List<String>> form, String... headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = request(path)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encoded(form)));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return send(request.build());
    }

    @Override
    public void close() {
        context.close();
    }

    String baseUrl() {
        return "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl() + path));
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private String encoded(Map<String, List<String>> form) {
        return form.entrySet().stream()
                .flatMap(field -> field.getValue().stream().map(value -> encode(field.getKey()) + "=" + encode(value)))
                .collect(Collectors.joining("&"));
    }

    private String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
