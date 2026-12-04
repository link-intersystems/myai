package com.linkintersystems.myai.port.out.throughput;

import com.linkintersystems.myai.domain.throughput.GeneratedTokens;
import java.util.Optional;

public interface TokenUsagePort {

    Optional<GeneratedTokens> generatedTokens(byte[] responseBody);
}
