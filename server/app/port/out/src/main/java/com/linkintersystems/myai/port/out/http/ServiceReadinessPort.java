package com.linkintersystems.myai.port.out.http;

import java.net.URI;

public interface ServiceReadinessPort {

    boolean answers(URI address);
}
