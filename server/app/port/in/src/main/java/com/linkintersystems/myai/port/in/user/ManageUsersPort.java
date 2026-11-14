package com.linkintersystems.myai.port.in.user;

import com.linkintersystems.myai.domain.user.RegistrationMode;
import java.util.List;

public interface ManageUsersPort {

    List<UserSummary> users();

    RegistrationMode registrationMode();

    void changeRegistrationMode(RegistrationMode mode);

    void approve(String name);

    void delete(String name, AuthenticatedUser acting);
}
