package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.function.Predicate;

public interface FollowLlmServiceLogsPort {

    void follow(LlmServiceId id, int tail, Predicate<String> lines);
}
