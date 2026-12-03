package br.com.cardapio.adapter.in.sse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** O log das conexões mostra só o tipo de aparelho, nunca o User-Agent inteiro (versões e modelos). */
class SseStreamsDeviceKindTest {

    @Test
    void theUserAgentBecomesOnlyTheKindOfDevice() {
        assertThat(SseStreams.deviceKind("Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")).isEqualTo("Android (celular)");
        assertThat(SseStreams.deviceKind("Mozilla/5.0 (Linux; Android 13; SM-X200) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")).isEqualTo("Android (tablet)");
        assertThat(SseStreams.deviceKind("Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15"))
                .isEqualTo("iPhone");
        assertThat(SseStreams.deviceKind("Mozilla/5.0 (Linux; Tizen 6.5) AppleWebKit/537.36 SMART-TV"))
                .isEqualTo("TV");
        assertThat(SseStreams.deviceKind("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0"))
                .isEqualTo("computador");
        assertThat(SseStreams.deviceKind(null)).isEqualTo("aparelho desconhecido");
    }
}
