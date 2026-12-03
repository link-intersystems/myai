package com.linkintersystems.myai.adapter.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.linkintersystems.myai.domain.backup.Backup;
import com.linkintersystems.myai.domain.backup.BackupUser;
import com.linkintersystems.myai.domain.backup.UnreadableBackupException;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.domain.service.WebInterfaceSelection;
import com.linkintersystems.myai.domain.user.ApiTokenHash;
import com.linkintersystems.myai.domain.user.PasswordHash;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.domain.user.UserRole;
import com.linkintersystems.myai.domain.user.UserStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class JacksonBackupCodecPortImplementorTest {

    private final JacksonBackupCodecPortImplementor codec = new JacksonBackupCodecPortImplementor();

    @Test
    void readsBackWhatItWrote() {
        LlmService strata = new LlmService(new LlmServiceId("s1"), new LlmServiceName("Strata"), new LlmServiceTypeId("strata"),
                Map.of("context", "32768"), new DeviceAssignment(Set.of(new LlmDeviceId("0000:03:00.0"))),
                new WebInterfaceSelection(Set.of(new WebInterfaceName("web"))), Optional.of(new LlmServiceUrlName("strata")));
        LlmService plain = new LlmService(new LlmServiceId("s2"), new LlmServiceName("Plain"), new LlmServiceTypeId("generic"),
                Map.of(), new DeviceAssignment(Set.of()));
        RoutingStrategyConfig strategy = new RoutingStrategyConfig(new RoutingStrategyId("r1"), new RoutingStrategyName("Models"),
                new RoutingStrategyTypeId("model-based"), Map.of("rules", "a=b"), RouterApiMode.ANTHROPIC, EffortOverride.MEDIUM);
        Backup backup = new Backup(List.of(strata, plain), Map.of(strata.id(), Map.of("token", "t")),
                new RouterSettings(Optional.of(strategy.id()), List.of(strategy)),
                List.of(new BackupUser(new UserName("ada"), UserRole.ADMIN, UserStatus.ACTIVE, Optional.of(new PasswordHash("p")),
                        Optional.of(new ApiTokenHash("t"))),
                        new BackupUser(new UserName("bob"), UserRole.USER, UserStatus.PENDING, Optional.empty(), Optional.empty())),
                InactiveExternalServices.NONE.deactivated(plain.id()),
                List.of(new LlmProfile(new LlmProfileId("p1"), new LlmProfileName("Coding"), Set.of(strata.id(), plain.id()),
                        Optional.of(strategy.id())), new LlmProfile(new LlmProfileId("p2"), new LlmProfileName("Empty"), Set.of(),
                        Optional.empty())));

        String written = codec.encode(backup);

        assertThat(written).contains("\"format\" : \"myai-backup\"");
        assertThat(codec.decode(written)).isEqualTo(backup);
    }

    @Test
    void readsABackupWithoutLlmProfilesAsOneWithNone() {
        assertThat(codec.decode("{\"format\":\"myai-backup\",\"version\":1}").profiles()).isEmpty();
    }

    @Test
    void readsABackupWithoutARouterApiModeAsOpenAi() {
        assertThat(codec.decode("{\"format\":\"myai-backup\",\"version\":1,\"routing\":{\"strategies\":[{\"id\":\"r1\",\"name\":\"R\",\"type\":\"t\"}]}}")
                .routing().strategies().getFirst().apiMode())
                .isEqualTo(RouterApiMode.OPENAI);
    }

    @Test
    void readsABackupWithoutAnEffortAsNoOverride() {
        assertThat(codec.decode("{\"format\":\"myai-backup\",\"version\":1,\"routing\":{\"strategies\":[{\"id\":\"r1\",\"name\":\"R\",\"type\":\"t\"}]}}")
                .routing().strategies().getFirst().effort())
                .isEqualTo(EffortOverride.NONE);
    }

    @Test
    void rejectsGarbageAnotherFormatAndInvalidValues() {
        assertThatThrownBy(() -> codec.decode("not json")).isInstanceOf(UnreadableBackupException.class);
        assertThatThrownBy(() -> codec.decode("{\"format\":\"other\",\"version\":1}")).isInstanceOf(UnreadableBackupException.class)
                .hasMessageContaining("myai-backup");
        assertThatThrownBy(() -> codec.decode("{\"format\":\"myai-backup\",\"version\":1,\"services\":[{\"id\":\"Bad Id\","
                + "\"name\":\"x\",\"type\":\"t\"}]}")).isInstanceOf(UnreadableBackupException.class);
    }
}
