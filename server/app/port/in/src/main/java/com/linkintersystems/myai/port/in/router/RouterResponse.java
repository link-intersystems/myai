package com.linkintersystems.myai.port.in.router;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

public interface RouterResponse {

    OutputStream start(int status, Map<String, String> headers) throws IOException;

    default void routed(RoutedTo routed) {
    }
}
