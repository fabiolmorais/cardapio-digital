package br.com.cardapio.adapter.out.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * A Cloud API do WhatsApp (app.whatsapp), da Meta. Os segredos vêm só de variáveis de ambiente.
 *
 * @param accessToken o token do usuário do sistema do OhChefe (provedor de tecnologia), que envia pelos
 *                    números conectados; vazio, nada sai
 * @param apiUrl      o endereço da Graph API (nos testes, um servidor falso)
 * @param apiVersion  a versão da Graph API ("v24.0"); a Meta mantém cada uma por uns dois anos
 */
@ConfigurationProperties("app.whatsapp")
record WhatsAppProperties(String accessToken, URI apiUrl, String apiVersion) {

    WhatsAppProperties {
        apiUrl = apiUrl == null ? URI.create("https://graph.facebook.com") : apiUrl;
        apiVersion = apiVersion == null || apiVersion.isBlank() ? "v24.0" : apiVersion;
    }

    boolean configured() {
        return accessToken != null && !accessToken.isBlank();
    }
}
