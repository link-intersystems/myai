package com.linkintersystems.myai.adapter.web.certificate;

import java.util.Objects;
import org.apache.catalina.connector.Connector;
import org.apache.coyote.http11.Http11NioProtocol;
import org.apache.tomcat.util.threads.VirtualThreadExecutor;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;

public final class HttpRedirectConnector implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

    private final HttpsRedirect redirect;

    public HttpRedirectConnector(HttpsRedirect redirect) {
        this.redirect = Objects.requireNonNull(redirect, "redirect");
    }

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        Connector connector = new Connector(Http11NioProtocol.class.getName());
        connector.setPort(redirect.port());
        ((Http11NioProtocol) connector.getProtocolHandler()).setExecutor(new VirtualThreadExecutor("myai-redirect-"));
        factory.addAdditionalTomcatConnectors(connector);
    }
}
