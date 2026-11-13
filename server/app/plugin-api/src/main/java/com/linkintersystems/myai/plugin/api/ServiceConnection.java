package com.linkintersystems.myai.plugin.api;

import java.util.function.Predicate;

public interface ServiceConnection {

    HttpResult get(String path);

    HttpResult post(String path, String json);

    HttpResult delete(String path, String json);

    HttpResult postStreaming(String path, String json, Predicate<String> lines);
}
