package com.coffee.payment;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookSignerTest {

    @Test
    void blankSecretStopsStartUp() {
        assertThatThrownBy(() -> new WebhookSigner(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PAYMENT_WEBHOOK_SECRET");
    }

    @Test
    void signsWithHmacSha256AsLowercaseHex() {
        // Known value: HMAC-SHA256 with key "key" of "The quick brown fox jumps over the lazy dog"
        WebhookSigner signer = new WebhookSigner("key");
        byte[] body = "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8);
        String expected = "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8";

        assertThat(signer.sign(body)).isEqualTo(expected);
        assertThat(signer.verify(body, expected)).isTrue();
        assertThat(signer.verify(body, expected.replace('f', 'e'))).isFalse();
        assertThat(signer.verify(body, null)).isFalse();
    }
}
