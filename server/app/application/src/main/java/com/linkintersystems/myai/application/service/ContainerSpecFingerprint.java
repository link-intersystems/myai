package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;

final class ContainerSpecFingerprint {

    String of(ContainerSpec spec, List<LlmServiceHostName> hostNames) {
        List<Object> canonical = List.of(hostNames, spec.image(), spec.entrypoint(), spec.command(),
                new TreeMap<>(spec.environment()), spec.deviceNodes(), spec.groups(), spec.volumes(), spec.hostMounts(),
                spec.shmSizeBytes(), spec.unlimitedMemlock(), spec.stopTimeout(), spec.apiPort());
        return HexFormat.of().formatHex(sha256().digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
