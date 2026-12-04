package br.com.cardapio.adapter.out.geo;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * O CEP, o mapa e as rotas da entrega (app.geo; ADR 0016, seções 4 e 5). As chaves vêm só de
 * variáveis de ambiente.
 *
 * @param provider          "live" usa o ViaCEP, o Google e o OpenRouteService; "fake" é o simulador
 *                          local (só com banco local); "none", o padrão, recusa tudo (só retirada)
 * @param googleApiKey      a chave do Google (Geocoding API), restrita a ela e com limite de gasto
 * @param openRouteServiceApiKey a chave do OpenRouteService (as rotas, pelo mapa aberto)
 * @param viaCepUrl         o endereço do ViaCEP (nos testes, um servidor falso)
 * @param googleUrl         o endereço da API do Google (nos testes, um servidor falso)
 * @param openRouteServiceUrl o endereço do OpenRouteService (nos testes, um servidor falso)
 */
@ConfigurationProperties("app.geo")
record GeoProperties(String provider, String googleApiKey, String openRouteServiceApiKey, URI viaCepUrl,
                     URI googleUrl, URI openRouteServiceUrl) {

    GeoProperties {
        viaCepUrl = viaCepUrl == null ? URI.create("https://viacep.com.br") : viaCepUrl;
        googleUrl = googleUrl == null ? URI.create("https://maps.googleapis.com") : googleUrl;
        openRouteServiceUrl = openRouteServiceUrl == null ? URI.create("https://api.openrouteservice.org")
                : openRouteServiceUrl;
    }

    static boolean present(String key) {
        return key != null && !key.isBlank();
    }
}
