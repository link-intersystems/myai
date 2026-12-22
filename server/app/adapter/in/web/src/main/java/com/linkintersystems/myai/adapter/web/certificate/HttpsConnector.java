package com.linkintersystems.myai.adapter.web.certificate;

import java.util.Objects;
import org.apache.catalina.connector.Connector;
import org.apache.coyote.http11.Http11NioProtocol;
import org.apache.tomcat.util.net.SSLHostConfig;
import org.apache.tomcat.util.net.SSLHostConfigCertificate;
import org.apache.tomcat.util.threads.VirtualThreadExecutor;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;

public final class HttpsConnector implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

    private final int port;
    private final ServerCertificate certificate;

    public HttpsConnector(int port, ServerCertificate certificate) {
        this.port = port;
        this.certificate = Objects.requireNonNull(certificate, "certificate");
    }

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        factory.addAdditionalTomcatConnectors(connector(certificate.files()));
    }

    private Connector connector(CertificateFiles files) {
        Connector connector = new Connector(Http11NioProtocol.class.getName());
        connector.setPort(port);
        connector.setScheme("https");
        connector.setSecure(true);
        Http11NioProtocol protocol = (Http11NioProtocol) connector.getProtocolHandler();
        protocol.setExecutor(new VirtualThreadExecutor("myai-https-"));
        protocol.setSSLEnabled(true);
        connector.addSslHostConfig(hostConfig(files));
        return connector;
    }

    private SSLHostConfig hostConfig(CertificateFiles files) {
        SSLHostConfig host = new SSLHostConfig();
        SSLHostConfigCertificate pem = new SSLHostConfigCertificate(host, SSLHostConfigCertificate.Type.UNDEFINED);
        pem.setCertificateFile(files.certificate().toAbsolutePath().toString());
        pem.setCertificateKeyFile(files.privateKey().toAbsolutePath().toString());
        host.addCertificate(pem);
        return host;
    }
}
