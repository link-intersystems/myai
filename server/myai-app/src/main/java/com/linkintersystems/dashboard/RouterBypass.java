package com.linkintersystems.dashboard;

/** What a bypassed router is served instead of a routing table: where to forward every request to. */
public record RouterBypass(Target bypass) {
    public record Target(String server, String url) {
    }
}
