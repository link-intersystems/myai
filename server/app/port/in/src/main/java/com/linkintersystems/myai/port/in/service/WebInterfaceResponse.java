package com.linkintersystems.myai.port.in.service;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

public interface WebInterfaceResponse {

    OutputStream start(int status, Map<String, String> headers) throws IOException;
}
