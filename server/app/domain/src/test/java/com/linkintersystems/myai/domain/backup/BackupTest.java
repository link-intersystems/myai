package com.linkintersystems.myai.domain.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BackupTest {

    private final LlmService ollama = new LlmService(new LlmServiceId("s1"), new LlmServiceName("Ollama"), new LlmServiceTypeId("ollama"),
            Map.of(), new DeviceAssignment(Set.of()));

    @Test
    void hasSecretsOnlyWhenTheyWereIncluded() {
        assertThat(new Backup(List.of(ollama), Map.of(), RouterSettings.NONE, List.of()).hasSecrets()).isFalse();
        assertThat(new Backup(List.of(ollama), Map.of(ollama.id(), Map.of("token", "t")), RouterSettings.NONE, List.of()).hasSecrets()).isTrue();
    }

    @Test
    void rejectsAUserListedTwice() {
        BackupUser ada = new BackupUser(new UserName("ada"), UserRole.USER, UserStatus.ACTIVE, Optional.empty(), Optional.empty());

        assertThatThrownBy(() -> new Backup(List.of(), Map.of(), RouterSettings.NONE, List.of(ada, ada)))
                .isInstanceOf(UnreadableBackupException.class);
    }

    @Test
    void rejectsAServiceListedTwiceAndSecretsOfAnUnlistedService() {
        assertThatThrownBy(() -> new Backup(List.of(ollama, ollama), Map.of(), RouterSettings.NONE, List.of()))
                .isInstanceOf(UnreadableBackupException.class);
        assertThatThrownBy(() -> new Backup(List.of(), Map.of(ollama.id(), Map.of("token", "t")), RouterSettings.NONE, List.of()))
                .isInstanceOf(UnreadableBackupException.class);
    }
}
