package com.linkintersystems.myai.port.out.http;

import com.linkintersystems.myai.plugin.api.HttpResult;
import java.net.URI;
import java.util.Optional;
import java.util.function.Predicate;

public interface ServiceHttpPort {

    HttpResult send(String method, URI uri, Optional<String> json);

    HttpResult stream(URI uri, String json, Predicate<String> lines);
}
