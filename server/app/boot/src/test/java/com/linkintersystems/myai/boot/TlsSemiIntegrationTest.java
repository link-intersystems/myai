package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.adapter.web.certificate.CertificateSubject;
import com.linkintersystems.myai.adapter.web.certificate.GeneratedServerCertificate;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TlsSemiIntegrationTest {

    @TempDir
    private Path root;

    @Test
    void servesHttpsWithACertificateItGeneratesForTheConfiguredName() throws Exception {
        int port = freePort();

        try (RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), List.of("myai.tls.enabled=true",
                "myai.tls.port=" + port, "myai.tls.common-name=localhost", "myai.tls.alternative-names=127.0.0.1"))) {
            Path certificate = root.resolve("data/secrets/tls/server.crt");
            HttpResponse<String> login = httpsGet(certificate, port, "/login");

            assertThat(login.statusCode()).isEqualTo(200);
            assertThat(served(login).getSubjectX500Principal().getName()).isEqualTo("CN=localhost");
            assertThat(myai.get("/login").statusCode()).isEqualTo(200);
        }
    }

    @Test
    void servesAProvidedCertificateAndGeneratesNone() throws Exception {
        int port = freePort();
        Path provided = root.resolve("provided");
        new GeneratedServerCertificate(provided, new CertificateSubject("localhost", List.of()), Clock.systemUTC()).files();

        try (RunningMyai ignored = new RunningMyai(root, new ContainerRuntimePortMock(), List.of("myai.tls.port=" + port,
                "myai.tls.enabled=true", "myai.tls.certificate=" + provided.resolve("server.crt"),
                "myai.tls.private-key=" + provided.resolve("server.key")))) {
            HttpResponse<String> login = httpsGet(provided.resolve("server.crt"), port, "/login");

            assertThat(served(login)).isEqualTo(read(provided.resolve("server.crt")));
            assertThat(root.resolve("data/secrets/tls")).doesNotExist();
        }
    }

    @Test
    void redirectsItsHttpRedirectPortToTheHttpsPort() throws Exception {
        int port = freePort();
        int redirect = freePort();

        try (RunningMyai myai = new RunningMyai(root, new ContainerRuntimePortMock(), List.of("myai.tls.enabled=true",
                "myai.tls.port=" + port, "myai.tls.redirect.port=" + redirect, "myai.tls.redirect.https-port=443"))) {
            HttpResponse<String> redirected = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + redirect + "/services?view=all")).build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(redirected.statusCode()).isEqualTo(301);
            assertThat(redirected.headers().firstValue("Location")).hasValue("https://localhost/services?view=all");
            assertThat(myai.get("/login").statusCode()).isEqualTo(200);
        }
    }

    private HttpResponse<String> httpsGet(Path trusted, int port, String path) throws Exception {
        HttpClient client = HttpClient.newBuilder().sslContext(trusting(trusted)).build();
        return client.send(HttpRequest.newBuilder(URI.create("https://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private SSLContext trusting(Path certificate) throws IOException, GeneralSecurityException {
        KeyStore trusted = KeyStore.getInstance(KeyStore.getDefaultType());
        trusted.load(null, null);
        trusted.setCertificateEntry("myai", read(certificate));
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(trusted);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, trust.getTrustManagers(), null);
        return context;
    }

    private X509Certificate served(HttpResponse<String> response) throws SSLPeerUnverifiedException {
        return (X509Certificate) response.sslSession().orElseThrow().getPeerCertificates()[0];
    }

    private X509Certificate read(Path certificate) throws IOException, GeneralSecurityException {
        try (InputStream in = Files.newInputStream(certificate)) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
    }

    private int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
