package com.linkintersystems.myai.port.in.containerfile;

public class ContainerFilesDisabledException extends RuntimeException {

    public ContainerFilesDisabledException() {
        super("Browsing container files is switched off");
    }
}
