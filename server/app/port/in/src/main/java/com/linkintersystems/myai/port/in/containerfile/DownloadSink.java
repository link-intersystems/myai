package com.linkintersystems.myai.port.in.containerfile;

import java.io.IOException;
import java.io.OutputStream;

@FunctionalInterface
public interface DownloadSink {

    OutputStream open(String fileName, long size) throws IOException;
}
