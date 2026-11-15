package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.application.user.PasswordChange;
import com.linkintersystems.myai.domain.backup.BackupUser;
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.User;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.port.in.backup.BackupRestore.Restored;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class RestoredUsers {

    private final UserRepositoryPort users;
    private final PasswordChange passwordChange;
    private final UserName acting;

    RestoredUsers(UserRepositoryPort users, PasswordChange passwordChange, UserName acting) {
        this.users = Objects.requireNonNull(users, "users");
        this.passwordChange = Objects.requireNonNull(passwordChange, "passwordChange");
        this.acting = Objects.requireNonNull(acting, "acting");
    }

    Result restore(List<BackupUser> restored) {
        List<Outcome> outcomes = restored.stream().map(this::restore).toList();
        return new Result(new Restored(count(outcomes, Kind.ADDED), count(outcomes, Kind.REPLACED)),
                outcomes.stream().filter(Outcome::withoutPassword).map(outcome -> outcome.user().value()).toList(),
                outcomes.stream().anyMatch(outcome -> outcome.kind() == Kind.KEPT));
    }

    private Outcome restore(BackupUser user) {
        if (user.name().equals(acting)) {
            return new Outcome(user.name(), Kind.KEPT, false);
        }
        Optional<User> existing = users.find(user.name());
        return existing.map(stored -> replace(stored, user)).orElseGet(() -> add(user));
    }

    private Outcome replace(User existing, BackupUser user) {
        User changed = user.appliedTo(existing);
        users.save(changed);
        if (user.changesPasswordOf(existing)) {
            passwordChange.ended(user.name());
        }
        return new Outcome(user.name(), Kind.REPLACED, changed.password().isUnset());
    }

    private Outcome add(BackupUser user) {
        User created = user.asNewUser().orElseGet(() -> new User(user.name(), PasswordHash.UNSET, user.role(), user.status(),
                user.apiToken()));
        users.save(created);
        return new Outcome(user.name(), Kind.ADDED, created.password().isUnset());
    }

    private int count(List<Outcome> outcomes, Kind kind) {
        return (int) outcomes.stream().filter(outcome -> outcome.kind() == kind).count();
    }

    record Result(Restored counts, List<String> withoutPassword, boolean actingKept) {

        Result {
            Objects.requireNonNull(counts, "counts");
            withoutPassword = List.copyOf(Objects.requireNonNull(withoutPassword, "withoutPassword"));
        }
    }

    private enum Kind {
        ADDED,
        REPLACED,
        KEPT
    }

    private record Outcome(UserName user, Kind kind, boolean withoutPassword) {
    }
}
