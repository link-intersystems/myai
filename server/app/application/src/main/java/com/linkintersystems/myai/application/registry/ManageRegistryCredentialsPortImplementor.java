package com.linkintersystems.myai.application.registry;

import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryCredentialSummary;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.registry.RegistryLoginResult;
import com.linkintersystems.myai.domain.secret.Secret;
import com.linkintersystems.myai.port.in.registry.ManageRegistryCredentialsPort;
import com.linkintersystems.myai.port.in.registry.SaveRegistryCredentialResult;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPort;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ManageRegistryCredentialsPortImplementor implements ManageRegistryCredentialsPort {

    private final RegistryCredentialStorePort store;
    private final RegistryLoginPort login;
    private final Clock clock;

    public ManageRegistryCredentialsPortImplementor(RegistryCredentialStorePort store, RegistryLoginPort login, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.login = Objects.requireNonNull(login, "login");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public synchronized List<RegistryCredentialSummary> credentials() {
        return store.load().summaries();
    }

    @Override
    public synchronized SaveRegistryCredentialResult save(String registry, String userName, String secret) {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(userName, "userName");
        Objects.requireNonNull(secret, "secret");
        Optional<SaveRegistryCredentialResult.Invalid> invalid = new RegistryCredentialForm(registry, userName, secret).invalid();
        if (invalid.isPresent()) {
            return invalid.get();
        }
        return saveIfAccepted(new RegistryCredential(new RegistryHost(registry), userName.strip(), new Secret(secret), clock.instant()));
    }

    @Override
    public synchronized void remove(RegistryHost registry) {
        Objects.requireNonNull(registry, "registry");
        store.save(store.load().without(registry));
    }

    private SaveRegistryCredentialResult saveIfAccepted(RegistryCredential credential) {
        return switch (login.login(credential)) {
            case RegistryLoginResult.Accepted accepted -> saved(credential);
            case RegistryLoginResult.Rejected rejected -> new SaveRegistryCredentialResult.LoginFailed(rejected.reason());
            case RegistryLoginResult.Unreachable unreachable -> new SaveRegistryCredentialResult.RegistryUnreachable(unreachable.reason());
        };
    }

    private SaveRegistryCredentialResult saved(RegistryCredential credential) {
        store.save(store.load().with(credential));
        return new SaveRegistryCredentialResult.Saved(credential.summary());
    }
}
