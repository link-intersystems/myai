package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.port.out.container.ContainerFilesPortMock;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPortMock;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPortMock;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

final class RunningMyai implements AutoCloseable {

    private final ConfigurableApplicationContext context;
    private final CookieManager cookies = new CookieManager();
    private final Path root;
    private final boolean ownsContext;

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
        this(root, containers, http, forwarding, List.of());
    }

    RunningMyai(Path root, ContainerRuntimePortMock containers, List<String> properties) {
        this(root, containers, new ServiceHttpPortMock(), new ForwardingPortMock(), properties);
    }

    private RunningMyai(Path root, ContainerRuntimePortMock containers, ServiceHttpPortMock http,
            ForwardingPortMock forwarding, List<String> properties) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(forwarding, "forwarding");
        Objects.requireNonNull(containers, "containers");
        Objects.requireNonNull(http, "http");
        this.root = root;
        this.ownsContext = true;
        this.context = new SpringApplicationBuilder(MyaiApplication.class)
                .initializers(context -> {
                    context.getBeanFactory().registerSingleton("containerRuntimePortMock", containers);
                    context.getBeanFactory().registerSingleton("serviceHttpPortMock", http);
                    context.getBeanFactory().registerSingleton("forwardingPortMock", forwarding);
                    context.getBeanFactory().registerSingleton("serviceReadinessPortMock", new ServiceReadinessPortMock());
                    context.getBeanFactory().registerSingleton("containerFilesPortMock", new ContainerFilesPortMock());
                    context.getBeanFactory().registerSingleton("imageRegistryPortMock", new ImageRegistryPortMock());
                    context.getBeanFactory().registerSingleton("registryLoginPortMock", new RegistryLoginPortMock());
                })
                .properties("server.port=0",
                        "myai.tls.enabled=false",
                        "myai.plugins.directory=" + root.resolve("plugins"),
                        "myai.plugins.bundled-directory=" + root.resolve("bundled"),
                        "myai.data-dir=" + root.resolve("data"),
                        "myai.devices.sys-root=" + root.resolve("sys"),
                        "myai.devices.proc-root=" + root.resolve("proc"),
                        "myai.devices.amdgpu-ids=" + root.resolve("share/libdrm/amdgpu.ids"),
                        "myai.devices.pci-ids=" + root.resolve("share/misc/pci.ids"))
                .properties(properties.toArray(String[]::new))
                .run();
        try {
            logIn("admin", initialAdminPassword());
        } catch (IOException | InterruptedException e) {
            context.close();
            throw new IllegalStateException("Cannot log in as admin", e);
        }
    }

    private RunningMyai(ConfigurableApplicationContext context, Path root) {
        this.context = context;
        this.root = root;
        this.ownsContext = false;
    }

    RunningMyai anotherBrowser() {
        return new RunningMyai(context, root);
    }

    String initialAdminPassword() throws IOException {
        return Files.readString(root.resolve("data/secrets/initial-admin-password")).strip();
    }

    HttpResponse<String> logIn(String name, String password) throws IOException, InterruptedException {
        return post("/login", Map.of("name", List.of(name), "password", List.of(password)));
    }

    String apiToken() throws IOException, InterruptedException {
        Matcher token = Pattern.compile("<code class=\"token\">([^<]+)</code>")
                .matcher(post("/account/api-token", Map.of()).body());
        if (!token.find()) {
            throw new IllegalStateException("No API token on the account page");
        }
        return token.group(1);
    }

    String routingStrategy(String type, String name) throws IOException, InterruptedException {
        String location = post("/routing", Map.of("type", List.of(type), "name", List.of(name))).headers().firstValue("Location")
                .orElseThrow(() -> new IllegalStateException("No routing strategy of type " + type + " was created"));
        return location.substring(location.indexOf("/routing/"));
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

    HttpResponse<String> upload(String path, String field, String fileName, String content) throws IOException, InterruptedException {
        String boundary = "myai-" + UUID.randomUUID();
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + field + "\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + content + "\r\n--" + boundary + "--\r\n";
        return send(request(path).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    @Override
    public void close() {
        if (ownsContext) {
            context.close();
        }
    }

    String baseUrl() {
        return "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl() + path));
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build()) {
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
