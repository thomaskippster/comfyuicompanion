package de.tki.comfyuicompanion.service.impl.bridge;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProxyUrlValidatorTest {

    private final ProxyUrlValidator validator = new ProxyUrlValidator();

    @Test
    @DisplayName("accepts loopback http(s) URLs")
    void acceptsLoopback() {
        assertThat(validator.isValidProxyUrl("http://127.0.0.1:8188")).isTrue();
        assertThat(validator.isValidProxyUrl("http://127.0.0.1:8188/templates/index.json")).isTrue();
        assertThat(validator.isValidProxyUrl("https://127.0.0.1/preview.png")).isTrue();
    }

    @Test
    @DisplayName("rejects non-loopback and non-http URLs")
    void rejectsUnsafeUrls() {
        assertThat(validator.isValidProxyUrl("http://example.com")).isFalse();
        assertThat(validator.isValidProxyUrl("http://169.254.169.254/latest/meta-data")).isFalse();
        assertThat(validator.isValidProxyUrl("http://192.168.1.1")).isFalse();
        assertThat(validator.isValidProxyUrl("file:///etc/passwd")).isFalse();
        assertThat(validator.isValidProxyUrl(null)).isFalse();
        assertThat(validator.isValidProxyUrl("")).isFalse();
    }
}
