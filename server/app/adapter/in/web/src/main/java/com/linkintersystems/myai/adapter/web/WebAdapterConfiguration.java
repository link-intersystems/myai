package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.audit.AdministerAuditLogPort;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.audit.ViewAuditSessionPort;
import com.linkintersystems.myai.port.in.backup.BackupPort;
import com.linkintersystems.myai.port.in.containerfile.BrowseContainerFilesPort;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import com.linkintersystems.myai.port.in.containerfile.DownloadContainerFilePort;
import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import com.linkintersystems.myai.port.in.device.ViewLlmDevicesPort;
import com.linkintersystems.myai.port.in.image.BrowseImageVersionsPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateSettingsPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerPort;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerSwitchPort;
import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import com.linkintersystems.myai.port.in.profile.LlmProfilesPort;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.in.registry.ManageRegistryCredentialsPort;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.CreateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RemoveRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.service.AuthenticateServicePort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceBindingPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.in.throughput.ThroughputMeteringPort;
import com.linkintersystems.myai.port.in.user.AuthenticateUserPort;
import com.linkintersystems.myai.port.in.user.ManageAccountPort;
import com.linkintersystems.myai.port.in.user.ManageUsersPort;
import com.linkintersystems.myai.port.in.user.RegisterUserPort;
import com.linkintersystems.myai.port.in.user.RememberMePort;
import com.linkintersystems.myai.port.in.user.RouterAccessPort;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WebAdapterConfiguration {

    @Bean
    CurrentPageFilter currentPageFilter() {
        return new CurrentPageFilter();
    }

    @Bean
    LegacyPathController legacyPathController() {
        return new LegacyPathController();
    }

    @Bean
    DashboardController dashboardController(ViewDashboardPort dashboard) {
        return new DashboardController(dashboard);
    }

    @Bean
    LlmDevicesController llmDevicesController(ViewLlmDevicesPort devices) {
        return new LlmDevicesController(devices);
    }

    @Bean
    PluginAssetController pluginAssetController(ReadPluginAssetPort assets) {
        return new PluginAssetController(assets);
    }

    @Bean
    LlmServicesController llmServicesController(ListLlmServicesPort services, ListLlmServiceTypesPort types,
            CreateLlmServicePort create, EditLlmServicePort edit, RemoveLlmServicePort remove, ServicePanelPort panels,
            ImageUpdateSettingsPort imageUpdateSettings, ImageUpdateCheckPort imageUpdateChecks) {
        return new LlmServicesController(services, types, create, edit, remove, panels, imageUpdateSettings, imageUpdateChecks);
    }

    @Bean
    ImageVersionsController imageVersionsController(BrowseImageVersionsPort versions) {
        return new ImageVersionsController(versions);
    }

    @Bean
    AuditController auditController(ListAuditSessionsPort sessions, ViewAuditSessionPort session,
            AdministerAuditLogPort administration) {
        return new AuditController(sessions, session, administration);
    }

    @Bean
    SecretsController secretsController(ManageRegistryCredentialsPort registryCredentials) {
        return new SecretsController(registryCredentials);
    }

    @Bean
    ImageUpdatesController imageUpdatesController(ImageUpdateSettingsPort imageUpdateSettings) {
        return new ImageUpdatesController(imageUpdateSettings);
    }

    @Bean
    WebInterfaceController webInterfaceController(ForwardWebInterfacePort webInterfaces, ListLlmServicesPort services) {
        return new WebInterfaceController(webInterfaces, services);
    }

    @Bean
    WebInterfaceLinks webInterfaceLinks(WebInterfaceFramingPort framing) {
        return new WebInterfaceLinks(framing);
    }

    @Bean
    ServicePanelController servicePanelController(ServicePanelPort panels) {
        return new ServicePanelController(panels);
    }

    @Bean
    LlmServiceLifecycleController llmServiceLifecycleController(LlmServiceLifecyclePort lifecycle,
            EditLlmServicePort edit, SwitchLlmProfilePort switcher) {
        return new LlmServiceLifecycleController(lifecycle, edit, switcher);
    }

    @Bean
    ExternalLlmServiceActivationController externalLlmServiceActivationController(ExternalLlmServiceActivationPort activation,
            SwitchLlmProfilePort switcher) {
        return new ExternalLlmServiceActivationController(activation, switcher);
    }

    @Bean
    LlmServiceLogsController llmServiceLogsController(FollowLlmServiceLogsPort logs) {
        return new LlmServiceLogsController(logs);
    }

    @Bean
    RouterController routerController(RouteRequestPort router) {
        return new RouterController(router);
    }

    @Bean
    RoutingPageController routingPageController(ListRoutingStrategiesPort strategies, CreateRoutingStrategyPort creation,
            EditRoutingStrategyPort editing, RemoveRoutingStrategyPort removal, ActivateRoutingStrategyPort activation,
            ThroughputMeteringPort throughput, SwitchLlmProfilePort switcher) {
        return new RoutingPageController(strategies, creation, editing, removal, activation, throughput, switcher);
    }

    @Bean
    ProfilesController profilesController(LlmProfilesPort profiles) {
        return new ProfilesController(profiles);
    }

    @Bean
    ProfileSwitchController profileSwitchController(SwitchLlmProfilePort switcher) {
        return new ProfileSwitchController(switcher);
    }

    @Bean
    SwitchInProgressResponse switchInProgressResponse() {
        return new SwitchInProgressResponse();
    }

    @Bean
    LlmProfilesLinks llmProfilesLinks(LlmProfilesPort profiles, SwitchLlmProfilePort switcher) {
        return new LlmProfilesLinks(profiles, switcher);
    }

    @Bean
    LoginController loginController(AuthenticateUserPort authentication, RegisterUserPort registration,
            RememberMePort rememberMe) {
        return new LoginController(authentication, registration, rememberMe);
    }

    @Bean
    RegistrationController registrationController(RegisterUserPort registration) {
        return new RegistrationController(registration);
    }

    @Bean
    AccountController accountController(ManageAccountPort account) {
        return new AccountController(account);
    }

    @Bean
    UsersController usersController(ManageUsersPort users, RouterAccessPort routerAccess, RememberMePort rememberMe,
            WebInterfaceFramingPort framing, LlmServiceBindingPort binding, ContainerFilesSettingsPort containerFiles,
            ModelManagerSwitchPort modelManagers) {
        return new UsersController(users, routerAccess, rememberMe, framing, binding, containerFiles, modelManagers);
    }

    @Bean
    ToolsController toolsController(BackupPort backup) {
        return new ToolsController(backup, Clock.systemUTC());
    }

    @Bean
    ContainerFilesController containerFilesController(BrowseContainerFilesPort browse, DownloadContainerFilePort download) {
        return new ContainerFilesController(browse, download);
    }

    @Bean
    ModelManagerController modelManagerController(ModelManagerPort manager, ModelManagerSwitchPort switches) {
        return new ModelManagerController(manager, switches);
    }

    @Bean
    ContainerFilesLinks containerFilesLinks(ContainerFilesSettingsPort settings) {
        return new ContainerFilesLinks(settings);
    }

    @Bean
    AuthenticationFilter authenticationFilter(AuthenticateUserPort authentication, RememberMePort rememberMe) {
        return new AuthenticationFilter(authentication, rememberMe);
    }

    @Bean
    ApiTokenFilter apiTokenFilter(AuthenticateUserPort authentication, RouterAccessPort access,
            AuthenticateServicePort services) {
        return new ApiTokenFilter(authentication, access, services);
    }

    @Bean
    CrossSiteRequestGuard crossSiteRequestGuard() {
        return new CrossSiteRequestGuard();
    }
}
