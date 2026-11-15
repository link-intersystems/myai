package com.linkintersystems.myai.plugins.searxngmcp;

import com.linkintersystems.myai.plugin.api.ImageBuildContext;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class BundledImage implements ImageBuildContext {

    private static final String BUILD_CONTEXT = "/image/searxng-mcp.tar";
    private static final String REPOSITORY = "myai-searxng-mcp";
    private static final int TAG_LENGTH = 12;

    String image() {
        return REPOSITORY + ":" + contentHash().substring(0, TAG_LENGTH);
    }

    @Override
    public InputStream open() throws IOException {
        InputStream context = BundledImage.class.getResourceAsStream(BUILD_CONTEXT);
        if (context == null) {
            throw new IOException("The plugin JAR contains no " + BUILD_CONTEXT);
        }
        return context;
    }

    private String contentHash() {
        MessageDigest sha256 = sha256();
        try (InputStream context = new DigestInputStream(open(), sha256)) {
            context.transferTo(OutputStream.nullOutputStream());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return HexFormat.of().formatHex(sha256.digest());
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
