package com.linkintersystems.myai.port.in.router;

import java.io.IOException;

public interface RouteRequestPort {

    void route(RouterRequest request, RouterResponse response) throws IOException;
}
