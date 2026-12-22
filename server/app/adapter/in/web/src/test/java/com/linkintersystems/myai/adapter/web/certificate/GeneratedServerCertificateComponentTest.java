package com.linkintersystems.myai.adapter.web.certificate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratedServerCertificateComponentTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    @TempDir
    Path data;

    @Test
    void generatesACertificateForTheCommonNameAndTheAlternativeNames() throws Exception {
        CertificateFiles files = generated(new CertificateSubject("ai.fritz.box", List.of("ai", "192.168.178.115")), NOW).files();

        X509Certificate certificate = certificate(files);
        assertThat(certificate.getSubjectX500Principal().getName()).isEqualTo("CN=ai.fritz.box");
        assertThat(certificate.getSubjectAlternativeNames()).containsExactly(
                List.of(2, "ai.fritz.box"), List.of(2, "ai"), List.of(7, "192.168.178.115"));
        assertThat(certificate.getNotAfter().toInstant()).isEqualTo(NOW.plus(Duration.ofDays(825)));
        assertThat(certificate.getBasicConstraints()).isEqualTo(-1);
        assertThat(certificate.getExtendedKeyUsage()).containsExactly("1.3.6.1.5.5.7.3.1");
    }

    @Test
    void writesAPrivateKeyThatOnlyTheOwnerCanRead() throws Exception {
        CertificateFiles files = generated(new CertificateSubject("ai.fritz.box", List.of()), NOW).files();

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(files.privateKey()))).isEqualTo("rw-------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(files.privateKey().getParent()))).isEqualTo("rwx------");
        assertThat(signedBy(files)).isTrue();
    }

    @Test
    void keepsTheCertificateWhileItServesTheSameNames() throws Exception {
        CertificateSubject subject = new CertificateSubject("ai.fritz.box", List.of("ai"));
        byte[] first = Files.readAllBytes(generated(subject, NOW).files().certificate());

        byte[] again = Files.readAllBytes(generated(new CertificateSubject("AI.fritz.box", List.of("ai", "ai")), NOW.plus(Duration.ofDays(700))).files().certificate());

        assertThat(again).isEqualTo(first);
    }

    @Test
    void generatesANewCertificateForAnotherName() throws Exception {
        byte[] first = Files.readAllBytes(generated(new CertificateSubject("ai.fritz.box", List.of()), NOW).files().certificate());

        CertificateFiles files = generated(new CertificateSubject("myai.example.org", List.of()), NOW).files();

        assertThat(Files.readAllBytes(files.certificate())).isNotEqualTo(first);
        assertThat(certificate(files).getSubjectX500Principal().getName()).isEqualTo("CN=myai.example.org");
        assertThat(signedBy(files)).isTrue();
    }

    @Test
    void renewsTheCertificateThirtyDaysBeforeItExpires() throws Exception {
        CertificateSubject subject = new CertificateSubject("ai.fritz.box", List.of());
        generated(subject, NOW).files();
        Instant renewal = NOW.plus(Duration.ofDays(825 - 30));

        CertificateFiles files = generated(subject, renewal).files();

        assertThat(certificate(files).getNotAfter().toInstant()).isEqualTo(renewal.plus(Duration.ofDays(825)));
    }

    @Test
    void replacesAnUnreadableCertificate() throws Exception {
        CertificateSubject subject = new CertificateSubject("ai.fritz.box", List.of());
        CertificateFiles files = generated(subject, NOW).files();
        Files.writeString(files.certificate(), "not a certificate");

        generated(subject, NOW).files();

        assertThat(certificate(files).getSubjectX500Principal().getName()).isEqualTo("CN=ai.fritz.box");
    }

    @Test
    void rejectsABlankName() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CertificateSubject(" ", List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new CertificateSubject("ai", List.of("")));
    }

    private GeneratedServerCertificate generated(CertificateSubject subject, Instant now) {
        return new GeneratedServerCertificate(data.resolve("secrets/tls"), subject, Clock.fixed(now, ZoneOffset.UTC));
    }

    private X509Certificate certificate(CertificateFiles files) throws IOException, GeneralSecurityException {
        try (InputStream in = Files.newInputStream(files.certificate())) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
    }

    private boolean signedBy(CertificateFiles files) throws IOException, GeneralSecurityException {
        String pem = Files.readString(files.privateKey());
        String body = pem.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "");
        RSAPrivateCrtKey key = (RSAPrivateCrtKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(body)));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(key);
        signature.update(new byte[] {1, 2, 3});
        byte[] signed = signature.sign();
        signature.initVerify(certificate(files).getPublicKey());
        signature.update(new byte[] {1, 2, 3});
        return signature.verify(signed);
    }
}
