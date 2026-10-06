package com.linkintersystems.dashboard;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.util.List;

@Validated
@ConfigurationProperties("dashboard")
public record DashboardProperties(@Min(1) @Max(3600) int refreshSeconds,
                                  @Min(1) @Max(60) int timeoutSeconds, @NotEmpty List<@Valid Server> servers) {
    public record Server(@NotBlank String name, @NotNull URI url, String token, String sslBundle) {
        @AssertTrue(message = "server URL must be HTTP(S), with a host and without query, fragment or credentials")
        public boolean isValidUrl() {
            return url != null && ("http".equalsIgnoreCase(url.getScheme()) || "https".equalsIgnoreCase(url.getScheme()))
                    && url.getHost() != null && url.getRawQuery() == null && url.getRawFragment() == null && url.getUserInfo() == null;
        }
    }
}
