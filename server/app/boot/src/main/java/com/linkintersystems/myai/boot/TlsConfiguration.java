package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.web.certificate.CertificateFiles;
import com.linkintersystems.myai.adapter.web.certificate.CertificateSubject;
import com.linkintersystems.myai.adapter.web.certificate.GeneratedServerCertificate;
import com.linkintersystems.myai.adapter.web.certificate.HttpRedirectConnector;
import com.linkintersystems.myai.adapter.web.certificate.HttpsConnector;
import com.linkintersystems.myai.adapter.web.certificate.HttpsRedirect;
import com.linkintersystems.myai.adapter.web.certificate.ProvidedServerCertificate;
import com.linkintersystems.myai.adapter.web.certificate.ServerCertificate;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TlsProperties.class)
@ConditionalOnProperty(prefix = "myai.tls", name = "enabled", havingValue = "true", matchIfMissing = true)
class TlsConfiguration {

    @Bean
    ServerCertificate serverCertificate(TlsProperties tls, ServiceProperties service) {
        return tls.providedCertificate()
                .<ServerCertificate>map(certificate -> new ProvidedServerCertificate(new CertificateFiles(certificate, tls.privateKey())))
                .orElseGet(() -> new GeneratedServerCertificate(service.dataDir().resolve("secrets/tls"),
                        new CertificateSubject(tls.commonName(), tls.alternativeNames()), Clock.systemUTC()));
    }

    @Bean
    HttpsConnector httpsConnector(TlsProperties tls, ServerCertificate serverCertificate) {
        return new HttpsConnector(tls.port(), serverCertificate);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "myai.tls.redirect", name = "port")
    static class RedirectConfiguration {

        @Bean
        HttpsRedirect httpsRedirect(TlsProperties tls) {
            return new HttpsRedirect(tls.redirect().port(), tls.redirectHttpsPort());
        }

        @Bean
        HttpRedirectConnector httpRedirectConnector(HttpsRedirect httpsRedirect) {
            return new HttpRedirectConnector(httpsRedirect);
        }
    }
}
