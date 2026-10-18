package com.linkintersystems.dashboard;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OllamaLibraryLinksTest {

    @Test
    void linksOnlyPagesWhoseHeadRequestSucceeded() throws Exception {
        var requests = new CopyOnWriteArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            var path = exchange.getRequestURI().getPath();
            var found = path.equals("/library/qwen3.6:35b") || path.equals("/user/model:7b");
            exchange.sendResponseHeaders(found ? 200 : 404, -1);
            exchange.close();
        });
        server.start();
        try {
            var links = new OllamaLibraryLinks(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"));
            var base = "http://127.0.0.1:" + server.getAddress().getPort();

            assertEquals(base + "/library/qwen3.6:35b", awaitUrl(links, "qwen3.6:35b"));
            assertEquals(base + "/user/model:7b", awaitUrl(links, "user/model:7b"));
            assertNull(awaitUrl(links, "qwen3.6-128k:latest"));
            assertNull(links.url("not a model"));

            // Results are cached: one HEAD request per model.
            links.url("qwen3.6:35b");
            links.url("qwen3.6-128k:latest");
            assertEquals(List.of("HEAD /library/qwen3.6:35b", "HEAD /user/model:7b", "HEAD /library/qwen3.6-128k:latest"),
                    requests);
        } finally {
            server.stop(0);
        }
    }

    /** The first call only starts the check, so poll until it has an answer or the time is up. */
    private static String awaitUrl(OllamaLibraryLinks links, String model) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            var url = links.url(model);
            if (url != null) return url;
            Thread.sleep(20);
        }
        return null;
    }
}
