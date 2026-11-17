package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonLlmProfileRepositoryPortImplementor;
import com.linkintersystems.myai.application.profile.ActiveLlmProfileGuard;
import com.linkintersystems.myai.application.profile.GuardedActivateRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.profile.GuardedExternalLlmServiceActivationPortImplementor;
import com.linkintersystems.myai.application.profile.GuardedLlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.profile.LlmProfileSwitcher;
import com.linkintersystems.myai.application.profile.LlmProfilesPortImplementor;
import com.linkintersystems.myai.application.profile.SwitchOperations;
import com.linkintersystems.myai.application.router.ActivateRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.ExternalLlmServiceActivationPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.profile.LlmProfilesPort;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration(proxyBeanMethods = false)
public class ProfileConfiguration {

    @Bean
    LlmProfileRepositoryPort llmProfileRepositoryPort(ServiceProperties properties) {
        return new JsonLlmProfileRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    LlmProfileSwitcher switchLlmProfilePort(LlmProfileRepositoryPort profiles, LlmServiceRepositoryPort services,
            LlmServiceTypes types, ContainerRuntimePort runtime, ExternalServiceActivationRepositoryPort activations,
            RouterSettingsRepositoryPort router, LlmServiceLifecyclePortImplementor lifecycle,
            ExternalLlmServiceActivationPortImplementor externalActivation, ActivateRoutingStrategyPortImplementor routing) {
        return new LlmProfileSwitcher(profiles, services, types, runtime, activations, router,
                new SwitchOperations(lifecycle, externalActivation, routing),
                run -> Thread.ofVirtual().name("llm-profile-switch").start(run));
    }

    @Bean
    ActiveLlmProfileGuard activeLlmProfileGuard(LlmProfileSwitcher switcher, LlmProfileRepositoryPort profiles) {
        return new ActiveLlmProfileGuard(switcher, profiles);
    }

    @Bean
    @Primary
    LlmServiceLifecyclePort manualLlmServiceLifecyclePort(LlmServiceLifecyclePortImplementor lifecycle, ActiveLlmProfileGuard guard) {
        return new GuardedLlmServiceLifecyclePortImplementor(lifecycle, guard);
    }

    @Bean
    @Primary
    ExternalLlmServiceActivationPort manualExternalLlmServiceActivationPort(ExternalLlmServiceActivationPortImplementor activation,
            ActiveLlmProfileGuard guard) {
        return new GuardedExternalLlmServiceActivationPortImplementor(activation, guard);
    }

    @Bean
    @Primary
    ActivateRoutingStrategyPort manualActivateRoutingStrategyPort(ActivateRoutingStrategyPortImplementor activation,
            ActiveLlmProfileGuard guard) {
        return new GuardedActivateRoutingStrategyPortImplementor(activation, guard);
    }

    @Bean
    LlmProfilesPort llmProfilesPort(LlmProfileRepositoryPort profiles, LlmServiceRepositoryPort services,
            LlmServiceTypes types, ListLlmDevicesPort devices, RouterSettingsRepositoryPort router, SwitchLlmProfilePort switcher,
            RoutingStrategyTypes strategyTypes) {
        return new LlmProfilesPortImplementor(profiles, services, types, devices, router, switcher, strategyTypes);
    }
}
