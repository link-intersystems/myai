package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

/**
 * The progress of an install, read from one line of the install command's output.
 *
 * @param fraction the part done, from 0 to 1
 * @param text a short text for the user, such as the file being downloaded
 */
public record ModelProgress(double fraction, String text) {

    public ModelProgress {
        Objects.requireNonNull(text, "text");
        if (!(fraction >= 0 && fraction <= 1)) {
            throw new IllegalArgumentException("Progress fraction out of range: " + fraction);
        }
    }
}
