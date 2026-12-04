package com.linkintersystems.myai.port.out.throughput;

import com.linkintersystems.myai.domain.throughput.GeneratedTokens;
import java.util.Optional;

public class TokenUsagePortMock implements TokenUsagePort {

    private Optional<GeneratedTokens> tokens = Optional.empty();
    private byte[] lastBody = new byte[0];

    @Override
    public synchronized Optional<GeneratedTokens> generatedTokens(byte[] responseBody) {
        lastBody = responseBody.clone();
        return tokens;
    }

    public synchronized void answer(GeneratedTokens generated) {
        tokens = Optional.of(generated);
    }

    public synchronized byte[] lastBody() {
        return lastBody.clone();
    }
}
