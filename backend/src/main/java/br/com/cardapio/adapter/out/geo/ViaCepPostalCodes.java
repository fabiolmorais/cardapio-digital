package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.application.port.out.geo.PostalCodePort;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.shared.model.PostalCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpRequest;
import java.util.Optional;

/** O CEP pelo ViaCEP (GET /ws/{cep}/json/): gratuito e sem chave. */
@Component
@ConditionalOnProperty(prefix = "app.geo", name = "provider", havingValue = "live")
@EnableConfigurationProperties(GeoProperties.class)
class ViaCepPostalCodes implements PostalCodePort {

    private static final String SERVICE = "ViaCEP";

    private final GeoProperties properties;
    private final GeoHttp http;

    ViaCepPostalCodes(GeoProperties properties, JsonMapper json) {
        this.properties = properties;
        this.http = new GeoHttp(json);
    }

    @Override
    public Optional<PostalAddress> find(PostalCode postalCode) {
        HttpRequest request = HttpRequest.newBuilder(properties.viaCepUrl().resolve("/ws/" + postalCode.value() + "/json/"))
                .timeout(GeoHttp.TIMEOUT)
                .GET()
                .build();
        GeoHttp.Answer answer = http.send(SERVICE, request);
        if (answer.status() == 400) {
            return Optional.empty();
        }
        if (answer.status() != 200) {
            throw GeoHttp.refused(SERVICE, answer.status());
        }
        JsonNode body = answer.body();
        // CEP que não existe: 200 com {"erro": true} (ou "true", nas versões novas).
        if (body.has("erro") || !body.has("localidade")) {
            return Optional.empty();
        }
        return Optional.of(new PostalAddress(postalCode, body.path("logradouro").asString(""),
                body.path("bairro").asString(""), body.path("localidade").asString(""), body.path("uf").asString("")));
    }
}
