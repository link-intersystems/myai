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
    // Servers are addressed by name (pulls, deletes, router.model-server), so names must be unique.
    @AssertTrue(message = "server names must be unique")
    public boolean isServerNamesUnique() {
        return servers == null || servers.stream().filter(s -> s != null).map(Server::name).distinct().count()
                == servers.stream().filter(s -> s != null).count();
    }

    /** The API a server speaks: Ollama's own, or only the OpenAI one (models from /v1/models, no management). */
    public enum Api {OLLAMA, OPENAI}

    public record Server(@NotBlank String name, @NotNull URI url, String token, String sslBundle, Api api) {
        public Server {
            api = api != null ? api : Api.OLLAMA;
        }

        public Server(String name, URI url, String token, String sslBundle) {
            this(name, url, token, sslBundle, Api.OLLAMA);
        }

        @AssertTrue(message = "server URL must be HTTP(S), with a host and without query, fragment or credentials")
        public boolean isValidUrl() {
            return url != null && ("http".equalsIgnoreCase(url.getScheme()) || "https".equalsIgnoreCase(url.getScheme()))
                    && url.getHost() != null && url.getRawQuery() == null && url.getRawFragment() == null && url.getUserInfo() == null;
        }
    }
}
