package com.linkintersystems.myai.port.in.image;

import java.util.List;

public interface ImageUpdateCheckPort {

    void checkDue();

    List<ImageUpdateProblem> problems();
}
