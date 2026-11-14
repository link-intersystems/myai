package com.linkintersystems.myai.port.out.container;

import java.io.IOException;
import java.io.OutputStream;

@FunctionalInterface
public interface FileSink {

    OutputStream open(String fileName, long size) throws IOException;
}
