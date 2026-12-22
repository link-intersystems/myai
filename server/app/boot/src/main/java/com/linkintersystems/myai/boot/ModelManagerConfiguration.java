package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonModelManagerSwitchRepositoryPortImplementor;
import com.linkintersystems.myai.application.modelmanager.LeftoverModelTasks;
import com.linkintersystems.myai.application.modelmanager.ModelManagerPortImplementor;
import com.linkintersystems.myai.application.modelmanager.ModelManagerStateChanges;
import com.linkintersystems.myai.application.modelmanager.ModelManagerSwitchPortImplementor;
import com.linkintersystems.myai.application.modelmanager.ModelQueues;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.application.service.ServiceStateChanges;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ModelManagerConfiguration {

    @Bean
    ModelManagerSwitchRepositoryPort modelManagerSwitchRepositoryPort(ServiceProperties properties) {
        return new JsonModelManagerSwitchRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    ModelManagedServices modelManagedServices(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            RegistryCredentialStorePort registryCredentials) {
        return new ModelManagedServices(repository, types, devices, secrets, runtime, http, registryCredentials);
    }

    @Bean(destroyMethod = "close")
    ExecutorService modelOperations() {
        return Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("model-operations-", 0).factory());
    }

    @Bean
    ModelQueues modelQueues(ModelManagedServices services, ExecutorService modelOperations) {
        return new ModelQueues(services, modelOperations, Clock.systemUTC());
    }

    @Bean
    ServiceStateChanges serviceStateChanges(ModelQueues queues, ModelManagerSwitchRepositoryPort switches) {
        return new ModelManagerStateChanges(queues, switches);
    }

    @Bean
    ModelManagerPortImplementor modelManagerPort(ModelManagedServices services, ModelManagerSwitchRepositoryPort switches,
            ModelQueues queues, RouterSettingsRepositoryPort routerSettings, RoutingStrategyTypes strategyTypes) {
        return new ModelManagerPortImplementor(services, switches, queues, routerSettings, strategyTypes);
    }

    @Bean
    ModelManagerSwitchPort modelManagerSwitchPort(ModelManagedServices services,
            ModelManagerSwitchRepositoryPort switches, ModelQueues queues) {
        return new ModelManagerSwitchPortImplementor(services, switches, queues);
    }

    @Bean
    LeftoverModelTasksRemoval leftoverModelTasksRemoval(ContainerRuntimePort runtime) {
        return new LeftoverModelTasksRemoval(new LeftoverModelTasks(runtime));
    }
}
