package com.linkintersystems.myai.plugin.api;

import java.io.IOException;
import java.io.InputStream;

public interface ImageBuildContext {

    InputStream open() throws IOException;
}
