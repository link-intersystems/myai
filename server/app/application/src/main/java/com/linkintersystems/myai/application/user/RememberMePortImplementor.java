package com.linkintersystems.myai.application.user;

import com.linkintersystems.myai.domain.user.RememberMeSettings;
import com.linkintersystems.myai.domain.user.RememberedLogin;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.in.user.RecalledLogin;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import com.linkintersystems.myai.port.out.user.RememberMeSettingsPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class RememberMePortImplementor implements RememberMePort {

    private static final Duration RENEWAL_GRANULARITY = Duration.ofMinutes(1);

    private final RememberedLoginRepositoryPort logins;
    private final RememberMeSettingsPort settings;
    private final UserRepositoryPort users;
    private final Clock clock;

    public RememberMePortImplementor(RememberedLoginRepositoryPort logins, RememberMeSettingsPort settings,
            UserRepositoryPort users, Clock clock) {
        this.logins = Objects.requireNonNull(logins, "logins");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.users = Objects.requireNonNull(users, "users");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public synchronized String remember(String name) {
        RememberMeSettings current = settings.settings();
        if (!current.enabled()) {
            throw new IllegalStateException("Remember me is switched off");
        }
        UserName user = new UserNames().required(name);
        Instant now = clock.instant();
        logins.deleteExpiredAt(now);
        String token = new ApiTokens("remember_").generate();
        logins.save(new RememberedLogin(new Sha256().hex(token), user, now.plus(current.duration())));
        return token;
    }

    @Override
    public synchronized Optional<RecalledLogin> recall(String token) {
        Objects.requireNonNull(token, "token");
        RememberMeSettings current = settings.settings();
        if (!current.enabled()) {
            return Optional.empty();
        }
        String hash = new Sha256().hex(token);
        Optional<RememberedLogin> login = logins.find(hash);
        Instant now = clock.instant();
        if (login.isPresent() && login.get().isExpiredAt(now)) {
            logins.delete(hash);
            return Optional.empty();
        }
        Optional<AuthenticatedUser> user = login.flatMap(found -> users.find(found.user()))
                .filter(User::isActive)
                .map(found -> new AuthenticatedUser(found.name().value(), found.isAdmin()));
        if (user.isEmpty()) {
            return Optional.empty();
        }
        RememberedLogin valid = login.get();
        if (current.renewOnUse() && valid.isRenewalDueAt(now, current.duration(), RENEWAL_GRANULARITY)) {
            valid = valid.renewedAt(now, current.duration());
            logins.save(valid);
        }
        return Optional.of(new RecalledLogin(user.get(), valid.expiresAt()));
    }

    @Override
    public synchronized void forget(String token) {
        logins.delete(new Sha256().hex(Objects.requireNonNull(token, "token")));
    }

    @Override
    public RememberMeSettings settings() {
        return settings.settings();
    }

    @Override
    public void change(RememberMeSettings changed) {
        settings.save(Objects.requireNonNull(changed, "changed"));
    }
}
