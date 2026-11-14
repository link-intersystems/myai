package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;

public class ContainerPathNotFoundException extends RuntimeException {

    public ContainerPathNotFoundException(ContainerPath path) {
        super("No such directory or file: " + path);
    }
}
