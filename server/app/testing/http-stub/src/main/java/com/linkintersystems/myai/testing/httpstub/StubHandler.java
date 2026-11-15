package com.linkintersystems.myai.testing.httpstub;

@FunctionalInterface
public interface StubHandler {

    StubResponse handle(StubRequest request);
}
