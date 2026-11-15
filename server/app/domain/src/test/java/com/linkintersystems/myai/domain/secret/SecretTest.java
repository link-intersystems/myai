package com.linkintersystems.myai.domain.secret;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SecretTest {

    @Test
    void revealsTheValueOnlyWhenAsked() {
        Secret secret = new Secret("s3cret");

        assertThat(secret.reveal()).isEqualTo("s3cret");
        assertThat(secret.toString()).isEqualTo("****");
    }

    @Test
    void rejectsAnEmptyValue() {
        assertThatThrownBy(() -> new Secret("")).isInstanceOf(IllegalArgumentException.class);
    }
}
