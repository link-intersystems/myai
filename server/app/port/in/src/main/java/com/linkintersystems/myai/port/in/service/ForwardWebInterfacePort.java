package com.linkintersystems.myai.port.in.service;

import java.io.IOException;

public interface ForwardWebInterfacePort {

    void forward(WebInterfaceRequest request, WebInterfaceResponse response) throws IOException;
}
