package com.linkintersystems.myai.adapter.file;

import java.util.Map;

record ExchangeDocument(String path, Map<String, String> requestHeaders, Body requestBody, int status,
        Map<String, String> responseHeaders, Body responseBody) {

    record Body(String encoding, String content) {
    }
}
