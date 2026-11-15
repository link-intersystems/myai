package com.linkintersystems.myai.application.registry;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import com.linkintersystems.myai.port.in.registry.SaveRegistryCredentialResult;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePortMock;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPortMock;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ManageRegistryCredentialsComponentTest {

    private static final Instant NOW = Instant.parse("2026-11-15T10:00:00Z");
    private static final RegistryHost GHCR = new RegistryHost("ghcr.io");

    private final RegistryCredentialStorePortMock store = new RegistryCredentialStorePortMock();
    private final RegistryLoginPortMock login = new RegistryLoginPortMock();
    private final ManageRegistryCredentialsPortImplementor port = new ManageRegistryCredentialsPortImplementor(store, login,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void savesACredentialTheRegistryAccepts() {
        SaveRegistryCredentialResult result = port.save("https://GHCR.io/", " octocat ", "s3cret");

        assertThat(result).isInstanceOf(SaveRegistryCredentialResult.Saved.class);
        assertThat(port.credentials()).singleElement().satisfies(summary -> {
            assertThat(summary.registry()).isEqualTo(GHCR);
            assertThat(summary.userName()).isEqualTo("octocat");
            assertThat(summary.savedAt()).isEqualTo(NOW);
        });
        assertThat(store.load().forRegistry(GHCR)).hasValueSatisfying(saved -> assertThat(saved.secret().reveal()).isEqualTo("s3cret"));
    }

    @Test
    void keepsThePreviousCredentialWhenTheRegistryRejectsTheNewOne() {
        port.save("ghcr.io", "octocat", "s3cret");
        login.answer(GHCR, new RegistryLoginResult.Rejected("ghcr.io rejected the user name"));

        SaveRegistryCredentialResult result = port.save("ghcr.io", "octocat", "wrong");

        assertThat(result).isEqualTo(new SaveRegistryCredentialResult.LoginFailed("ghcr.io rejected the user name"));
        assertThat(store.load().forRegistry(GHCR)).hasValueSatisfying(saved -> assertThat(saved.secret().reveal()).isEqualTo("s3cret"));
    }

    @Test
    void savesNothingWhenTheRegistryCannotBeReached() {
        login.answer(GHCR, new RegistryLoginResult.Unreachable("cannot reach ghcr.io"));

        assertThat(port.save("ghcr.io", "octocat", "s3cret")).isEqualTo(new SaveRegistryCredentialResult.RegistryUnreachable("cannot reach ghcr.io"));
        assertThat(port.credentials()).isEmpty();
    }

    @Test
    void rejectsInvalidFieldsWithoutTryingToLogIn() {
        assertThat(port.save("ghcr.io/owner", "octocat", "s3cret")).isInstanceOfSatisfying(SaveRegistryCredentialResult.Invalid.class,
                invalid -> assertThat(invalid.field()).isEqualTo("registry"));
        assertThat(port.save("ghcr.io", " ", "s3cret")).isEqualTo(new SaveRegistryCredentialResult.Invalid("userName", "Enter the user name"));
        assertThat(port.save("ghcr.io", "octocat", "")).isInstanceOfSatisfying(SaveRegistryCredentialResult.Invalid.class,
                invalid -> assertThat(invalid.field()).isEqualTo("secret"));
        assertThat(login.attempts()).isEmpty();
    }

    @Test
    void replacesAndRemovesTheCredentialOfARegistry() {
        port.save("ghcr.io", "octocat", "s3cret");
        port.save("docker.io", "whale", "s3cret");
        port.save("ghcr.io", "hubot", "other");

        assertThat(port.credentials()).extracting(summary -> summary.userName()).containsExactly("whale", "hubot");

        port.remove(GHCR);

        assertThat(port.credentials()).extracting(summary -> summary.registry().value()).containsExactly("docker.io");
    }
}
