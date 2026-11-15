package com.linkintersystems.myai.adapter.http;

import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPort;
import com.linkintersystems.myai.port.out.router.UpstreamResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class JdkForwardingPortImplementor implements ForwardingPort {

    private static final Set<String> NOT_FORWARDED = Set.of("connection", "content-length", "transfer-encoding",
            "keep-alive", "upgrade", ":status");
    private static final int CHUNK = 8192;

    @Override
    public void forward(ForwardedRequest request, UpstreamResponse response) throws IOException {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .version(HttpClient.Version.HTTP_1_1).build()) {
            HttpResponse<InputStream> upstream = client.send(httpRequest(request), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = upstream.body(); OutputStream out = response.start(upstream.statusCode(), headers(upstream))) {
                copyFlushing(in, out);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while forwarding to " + request.uri(), e);
        }
    }

    private HttpRequest httpRequest(ForwardedRequest request) {
        HttpRequest.BodyPublisher body = request.body().length == 0 ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(request.body());
        HttpRequest.Builder builder = HttpRequest.newBuilder(request.uri()).method(request.method(), body);
        request.headers().forEach(builder::header);
        return builder.build();
    }

    private Map<String, String> headers(HttpResponse<InputStream> upstream) {
        Map<String, String> headers = new LinkedHashMap<>();
        upstream.headers().map().forEach((name, values) -> {
            if (!NOT_FORWARDED.contains(name.toLowerCase(Locale.ROOT)) && !values.isEmpty()) {
                headers.put(name, String.join(", ", values));
            }
        });
        return headers;
    }

    private void copyFlushing(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[CHUNK];
        for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
            out.write(buffer, 0, read);
            out.flush();
        }
    }
}
