package com.linkintersystems.myai.adapter.registry;

import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import java.net.http.HttpResponse;

final class LoginAnswers {

    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;

    RegistryLoginResult of(HttpResponse<String> response) {
        if (isSuccessful(response)) {
            return new RegistryLoginResult.Accepted();
        }
        if (isRefusal(response)) {
            return rejected(response);
        }
        return unexpected(response);
    }

    boolean isSuccessful(HttpResponse<String> response) {
        return response.statusCode() >= 200 && response.statusCode() < 300;
    }

    boolean isRefusal(HttpResponse<String> response) {
        return response.statusCode() == UNAUTHORIZED || response.statusCode() == FORBIDDEN;
    }

    RegistryLoginResult rejected(HttpResponse<String> response) {
        return new RegistryLoginResult.Rejected(response.uri().getAuthority() + " rejected the user name or the password or access token");
    }

    RegistryLoginResult unexpected(HttpResponse<String> response) {
        return new RegistryLoginResult.Unreachable("status " + response.statusCode() + " from " + response.uri().getAuthority());
    }
}
