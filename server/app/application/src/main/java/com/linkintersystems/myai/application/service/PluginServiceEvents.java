package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServiceListener;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;

public final class PluginServiceEvents implements ServiceEvents {

    private static final System.Logger LOG = System.getLogger(PluginServiceEvents.class.getName());

    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final ServiceHttpPort http;
    private final ServiceReadinessPort readiness;
    private final ReadinessPolling polling;
    private final Executor background;

    public PluginServiceEvents(LlmServiceTypes types, ListLlmDevicesPort devices, SecretStorePort secrets,
            ContainerRuntimePort runtime, ServiceHttpPort http, ServiceReadinessPort readiness, ReadinessPolling polling,
            Executor background) {
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.http = Objects.requireNonNull(http, "http");
        this.readiness = Objects.requireNonNull(readiness, "readiness");
        this.polling = Objects.requireNonNull(polling, "polling");
        this.background = Objects.requireNonNull(background, "background");
    }

    @Override
    public void created(LlmService service) {
        notify(service, "created", ServiceListener::created);
    }

    @Override
    public void changed(LlmService service) {
        notify(service, "changed", ServiceListener::changed);
    }

    @Override
    public void started(LlmService service) {
        notify(service, "started", (listener, config) -> {
            listener.started(config);
            awaitReady(service, listener, config);
        });
    }

    @Override
    public void stopped(LlmService service) {
        notify(service, "stopped", ServiceListener::stopped);
    }

    @Override
    public void removed(LlmService service) {
        notify(service, "removed", ServiceListener::removed);
    }

    private void notify(LlmService service, String event, BiConsumer<ServiceListener, LlmServiceConfig> delivery) {
        Objects.requireNonNull(service, "service");
        Optional<ServiceListener> listener = listenerOf(service);
        if (listener.isEmpty()) {
            return;
        }
        LlmServiceConfig config = new LlmServiceConfigs(secrets).forContainer(service, devices.devices());
        background.execute(() -> deliver(service, event, () -> delivery.accept(listener.get(), config)));
    }

    private Optional<ServiceListener> listenerOf(LlmService service) {
        return types.find(service.type()).map(ProvidedLlmServiceType::type)
                .filter(ServiceListener.class::isInstance).map(ServiceListener.class::cast);
    }

    private void deliver(LlmService service, String event, Runnable delivery) {
        try {
            delivery.run();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The plugin of " + service.name() + " failed on the event " + event, e);
        }
    }

    private void awaitReady(LlmService service, ServiceListener listener, LlmServiceConfig config) {
        Optional<ProvidedLlmServiceType> type = types.find(service.type());
        for (int attempt = 0; attempt < polling.attempts() && type.isPresent(); attempt++) {
            Optional<URI> address = new ServiceAddresses(runtime).addressOf(service, type.get(), config);
            if (address.isEmpty()) {
                return;
            }
            if (readiness.answers(address.get())) {
                listener.ready(config, connection(type.get(), config, address.get()));
                return;
            }
            pause();
        }
        LOG.log(System.Logger.Level.WARNING, service.name() + " did not answer in time, so its plugin is not told it is ready");
    }

    private ServiceConnection connection(ProvidedLlmServiceType type, LlmServiceConfig config, URI address) {
        return new HttpServiceConnection(address, new ServiceCredentials().headersFor(type.type(), config), http);
    }

    private void pause() {
        try {
            Thread.sleep(polling.interval());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Waiting for the service to answer was interrupted", e);
        }
    }
}
