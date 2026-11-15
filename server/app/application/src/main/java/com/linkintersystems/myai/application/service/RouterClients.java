package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RouterAccess;
import com.linkintersystems.myai.plugin.api.RouterClient;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPort;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class RouterClients {

    private static final String PREFIX = "myai_svc_";
    private static final String ALGORITHM = "HmacSHA256";

    private final ServiceTokenKeyPort keys;
    private final String routerUrl;

    public RouterClients(ServiceTokenKeyPort keys, String routerUrl) {
        this.keys = Objects.requireNonNull(keys, "keys");
        this.routerUrl = Objects.requireNonNull(routerUrl, "routerUrl");
    }

    ContainerSpec withRouterAccess(ContainerSpec spec, LlmServiceType type, LlmServiceConfig config) {
        if (!(type instanceof RouterClient client)) {
            return spec;
        }
        Map<String, String> environment = new LinkedHashMap<>(spec.environment());
        environment.putAll(client.routerEnvironment(config,
                new RouterAccess(routerUrl, new Secret(tokenOf(new LlmServiceId(config.id()))))));
        return new ContainerSpec(spec.image(), spec.entrypoint(), spec.command(), environment, spec.deviceNodes(), spec.groups(),
                spec.volumes(), spec.hostMounts(), spec.shmSizeBytes(), spec.unlimitedMemlock(), spec.stopTimeout(), spec.apiPort(),
                spec.buildContext());
    }

    Optional<LlmServiceId> serviceOf(String token) {
        if (!token.startsWith(PREFIX) || token.length() <= PREFIX.length() + 65) {
            return Optional.empty();
        }
        int separator = token.lastIndexOf('_');
        String id = token.substring(PREFIX.length(), separator);
        try {
            LlmServiceId service = new LlmServiceId(id);
            byte[] expected = tokenOf(service).getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(expected, token.getBytes(StandardCharsets.UTF_8)) ? Optional.of(service) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String tokenOf(LlmServiceId service) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(keys.key(), ALGORITHM));
            return PREFIX + service.value() + "_" + HexFormat.of().formatHex(mac.doFinal(service.value().getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " is not available", e);
        }
    }
}
