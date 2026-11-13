package com.linkintersystems.myai.port.out.router;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

public interface UpstreamResponse {

    OutputStream start(int status, Map<String, String> headers) throws IOException;
}
