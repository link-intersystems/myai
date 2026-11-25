package com.linkintersystems.myai.adapter.file;

import com.linkintersystems.myai.domain.audit.RecordedExchange;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class ExchangeDocuments {

    private static final String TEXT = "utf-8";
    private static final String BASE64 = "base64";

    ExchangeDocument document(RecordedExchange exchange) {
        return new ExchangeDocument(exchange.path(), exchange.requestHeaders(), body(exchange.requestBody()),
                exchange.status(), exchange.responseHeaders(), body(exchange.responseBody()));
    }

    RecordedExchange exchange(ExchangeDocument document) {
        return new RecordedExchange(document.path(), document.requestHeaders(), bytes(document.requestBody()),
                document.status(), document.responseHeaders(), bytes(document.responseBody()));
    }

    private ExchangeDocument.Body body(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
            return new ExchangeDocument.Body(TEXT, text);
        } catch (CharacterCodingException e) {
            return new ExchangeDocument.Body(BASE64, Base64.getEncoder().encodeToString(content));
        }
    }

    private byte[] bytes(ExchangeDocument.Body body) {
        return body.encoding().equals(BASE64)
                ? Base64.getDecoder().decode(body.content())
                : body.content().getBytes(StandardCharsets.UTF_8);
    }
}
