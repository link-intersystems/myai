package com.linkintersystems.myai.port.in.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.domain.user.UserRole;
import java.util.List;

public interface ManageUsersPort {

    List<UserSummary> users();

    RegistrationMode registrationMode();

    void changeRegistrationMode(RegistrationMode mode);

    void approve(String name);

    void changeRole(String name, UserRole role, AuthenticatedUser acting);

    void delete(String name, AuthenticatedUser acting);

    void setPassword(String name, String password);
}
