package com.linkintersystems.myai.application.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.RememberMeSettings;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.in.user.RecalledLogin;
import com.linkintersystems.myai.port.in.user.RegistrationOutcome;
import com.linkintersystems.myai.port.in.user.UserSummary;
import com.linkintersystems.myai.port.out.user.InitialPasswordPortMock;
import com.linkintersystems.myai.port.out.user.RegistrationSettingsPortMock;
import com.linkintersystems.myai.port.out.user.RememberMeSettingsPortMock;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPortMock;
import com.linkintersystems.myai.port.out.user.UserRepositoryPortMock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class UsersComponentTest {

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-11-14T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final UserRepositoryPortMock users = new UserRepositoryPortMock();
    private final RegistrationSettingsPortMock settings = new RegistrationSettingsPortMock();
    private final InitialPasswordPortMock initialPassword = new InitialPasswordPortMock();
    private final RememberedLoginRepositoryPortMock rememberedLogins = new RememberedLoginRepositoryPortMock();
    private final InitializeUsersPortImplementor initialize = new InitializeUsersPortImplementor(users, initialPassword);
    private final AuthenticateUserPortImplementor authentication = new AuthenticateUserPortImplementor(users);
    private final RegisterUserPortImplementor registration = new RegisterUserPortImplementor(users, settings);
    private final ManageUsersPortImplementor management = new ManageUsersPortImplementor(users, settings, rememberedLogins, initialPassword);
    private final ManageAccountPortImplementor account = new ManageAccountPortImplementor(users, initialPassword, rememberedLogins);

    @Test
    void createsOnlyTheAdminWithARandomPublishedPasswordOnce() {
        initialize.initialize();
        String password = initialPassword.published().orElseThrow();
        initialize.initialize();

        assertThat(password).hasSizeGreaterThanOrEqualTo(20).isEqualTo(initialPassword.published().orElseThrow());
        assertThat(authentication.login("admin", password)).contains(new AuthenticatedUser("admin", true));
        assertThat(authentication.login("admin", "wrong")).isEmpty();
        assertThat(authentication.login("nobody", password)).isEmpty();
    }

    @Test
    void withdrawsTheInitialPasswordWhenTheAdminChangesIt() {
        initialize.initialize();
        String initial = initialPassword.published().orElseThrow();

        assertThatIllegalArgumentException().isThrownBy(() -> account.changePassword("admin", "wrong", "changed-1"));
        assertThatIllegalArgumentException().isThrownBy(() -> account.changePassword("admin", initial, "short"));
        account.changePassword("admin", initial, "changed-1");

        assertThat(initialPassword.published()).isEmpty();
        assertThat(authentication.login("admin", "changed-1")).isPresent();
    }

    @Test
    void letsAnAdminSetAPasswordWhichEndsRememberedLoginsAndTheInitialPassword() {
        initialize.initialize();
        String initial = initialPassword.published().orElseThrow();
        settings.save(RegistrationMode.AUTOMATIC_APPROVAL);
        registration.register("ada", "lovelace1");
        RememberMeSettingsPortMock rememberSettings = new RememberMeSettingsPortMock();
        rememberSettings.save(new RememberMeSettings(true, Duration.ofDays(2), true));
        RememberMePortImplementor rememberMe = new RememberMePortImplementor(rememberedLogins, rememberSettings, users, new MutableClock());
        String remembered = rememberMe.remember("ada");

        assertThatIllegalArgumentException().isThrownBy(() -> management.setPassword("ada", "short"));
        management.setPassword("ada", "babbage12");
        management.setPassword("admin", "changed-by-admin");

        assertThat(authentication.login("ada", "lovelace1")).isEmpty();
        assertThat(authentication.login("ada", "babbage12")).isPresent();
        assertThat(rememberMe.recall(remembered)).isEmpty();
        assertThat(initialPassword.published()).isEmpty();
        assertThat(authentication.login("admin", initial)).isEmpty();
        assertThat(management.users()).allMatch(UserSummary::hasPassword);
    }

    @Test
    void registersOnlyWhileOpenAndActivatesAfterApprovalOrAtOnce() {
        assertThat(registration.register("ada", "lovelace1")).isInstanceOf(RegistrationOutcome.Rejected.class);

        settings.save(RegistrationMode.MANUAL_APPROVAL);
        assertThat(registration.register("ada", "lovelace1")).isInstanceOf(RegistrationOutcome.AwaitingApproval.class);
        assertThat(registration.register("ada", "lovelace1")).isEqualTo(new RegistrationOutcome.Rejected("The user name is taken"));
        assertThat(authentication.login("ada", "lovelace1")).isEmpty();
        management.approve("ada");
        assertThat(authentication.login("ada", "lovelace1")).contains(new AuthenticatedUser("ada", false));

        settings.save(RegistrationMode.AUTOMATIC_APPROVAL);
        assertThat(registration.register("bob", "builder12")).isInstanceOf(RegistrationOutcome.Active.class);
        assertThat(registration.register("Not Valid", "builder12")).isInstanceOf(RegistrationOutcome.Rejected.class);
        assertThat(registration.register("eve", "short")).isInstanceOf(RegistrationOutcome.Rejected.class);
    }

    @Test
    void authenticatesByTheCurrentApiTokenOfAnActiveUserOnly() {
        initialize.initialize();
        String first = account.renewApiToken("admin");
        assertThat(authentication.byApiToken(first)).contains(new AuthenticatedUser("admin", true));

        String second = account.renewApiToken("admin");

        assertThat(authentication.byApiToken(first)).isEmpty();
        assertThat(authentication.byApiToken(second)).isPresent();
        assertThat(account.hasApiToken("admin")).isTrue();
    }

    @Test
    void recallsARememberedLoginUntilItExpiresTheUserChangesThePasswordOrForgetsIt() {
        MutableClock clock = new MutableClock();
        RememberMeSettingsPortMock rememberSettings = new RememberMeSettingsPortMock();
        RememberMePortImplementor rememberMe = new RememberMePortImplementor(rememberedLogins, rememberSettings, users, clock);
        initialize.initialize();
        rememberSettings.save(new RememberMeSettings(true, Duration.ofDays(2), true));

        String token = rememberMe.remember("admin");
        assertThat(rememberMe.recall(token)).map(RecalledLogin::user).contains(new AuthenticatedUser("admin", true));
        assertThat(rememberMe.recall("remember_unknown")).isEmpty();
        clock.advance(Duration.ofDays(1));
        assertThat(rememberMe.recall(token)).isPresent();
        clock.advance(Duration.ofHours(47));
        assertThat(rememberMe.recall(token)).as("renewed by the last use").isPresent();
        clock.advance(Duration.ofDays(2));
        assertThat(rememberMe.recall(token)).isEmpty();

        rememberSettings.save(new RememberMeSettings(true, Duration.ofDays(2), false));
        String fixed = rememberMe.remember("admin");
        Instant fixedUntil = clock.instant().plus(Duration.ofDays(2));
        clock.advance(Duration.ofDays(1));
        assertThat(rememberMe.recall(fixed)).map(RecalledLogin::expiresAt).contains(fixedUntil);
        clock.advance(Duration.ofDays(1));
        assertThat(rememberMe.recall(fixed)).as("not renewed").isEmpty();
        rememberSettings.save(new RememberMeSettings(true, Duration.ofDays(2), true));

        String second = rememberMe.remember("admin");
        String third = rememberMe.remember("admin");
        rememberMe.forget(second);
        assertThat(rememberMe.recall(second)).isEmpty();
        account.changePassword("admin", initialPassword.published().orElseThrow(), "changed-1");
        assertThat(rememberMe.recall(third)).isEmpty();
        String fourth = rememberMe.remember("admin");
        rememberMe.change(new RememberMeSettings(false, Duration.ofDays(2), true));
        assertThat(rememberMe.recall(fourth)).isEmpty();
        assertThatIllegalStateException().isThrownBy(() -> rememberMe.remember("admin"));
        assertThatIllegalArgumentException().isThrownBy(() -> new RememberMeSettings(true, Duration.ofDays(366), true));
    }

    @Test
    void changesTheRoleOfOtherUsersButNeverOfTheActingUser() {
        initialize.initialize();
        settings.save(RegistrationMode.AUTOMATIC_APPROVAL);
        registration.register("ada", "lovelace1");
        AuthenticatedUser admin = new AuthenticatedUser("admin", true);

        management.changeRole("ada", UserRole.ADMIN, admin);
        assertThat(management.users()).extracting(user -> user.name() + " " + user.admin())
                .containsExactly("ada true", "admin true");

        management.changeRole("ada", UserRole.USER, admin);
        assertThat(management.users()).extracting(user -> user.name() + " " + user.admin())
                .containsExactly("ada false", "admin true");
        assertThatIllegalArgumentException().isThrownBy(() -> management.changeRole("admin", UserRole.USER, admin));
        assertThatIllegalArgumentException().isThrownBy(() -> management.changeRole("nobody", UserRole.ADMIN, admin));
    }

    @Test
    void neverDeletesTheActingUser() {
        initialize.initialize();
        settings.save(RegistrationMode.AUTOMATIC_APPROVAL);
        registration.register("ada", "lovelace1");
        AuthenticatedUser admin = new AuthenticatedUser("admin", true);

        assertThatIllegalArgumentException().isThrownBy(() -> management.delete("admin", admin));
        management.delete("ada", admin);

        assertThat(management.users()).extracting(user -> user.name()).containsExactly("admin");
    }
}
