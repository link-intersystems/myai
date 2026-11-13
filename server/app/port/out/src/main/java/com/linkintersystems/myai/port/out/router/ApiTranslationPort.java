package com.linkintersystems.myai.port.out.router;

import com.linkintersystems.myai.plugin.api.ApiFlavor;

public interface ApiTranslationPort {

    byte[] request(ApiFlavor client, ApiFlavor service, byte[] body);

    UpstreamResponse response(ApiFlavor client, ApiFlavor service, UpstreamResponse clientResponse);
}
