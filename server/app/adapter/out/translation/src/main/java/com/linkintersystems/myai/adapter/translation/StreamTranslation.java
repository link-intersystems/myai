package com.linkintersystems.myai.adapter.translation;

import java.io.IOException;

interface StreamTranslation {

    void line(String line) throws IOException;

    void finish() throws IOException;
}
