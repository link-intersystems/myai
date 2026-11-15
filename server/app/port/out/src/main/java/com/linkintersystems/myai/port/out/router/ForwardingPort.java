package com.linkintersystems.myai.port.out.router;

import java.io.IOException;

public interface ForwardingPort {

    void forward(ForwardedRequest request, UpstreamResponse response) throws IOException;
}
