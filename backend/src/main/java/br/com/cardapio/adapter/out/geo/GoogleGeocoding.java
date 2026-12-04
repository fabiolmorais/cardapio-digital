package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * O ponto aproximado do endereço pela Geocoding API do Google (ADR 0016, seção 5): no Brasil, a numeração
 * das casas do mapa aberto é fraca. Só o Brasil, em português. O resultado não é guardado aqui (os termos
 * limitam a guarda das coordenadas): o que fica é o pino que a pessoa confirma no mapa.
 */
@Component
@ConditionalOnProperty(prefix = "app.geo", name = "provider", havingValue = "live")
@EnableConfigurationProperties(GeoProperties.class)
class GoogleGeocoding implements GeocodingPort {

    private static final String SERVICE = "Google Geocoding";

    private final GeoProperties properties;
    private final GeoHttp http;

    GoogleGeocoding(GeoProperties properties, JsonMapper json) {
        this.properties = properties;
        this.http = new GeoHttp(json);
    }

    @Override
    public Optional<GeoPoint> locate(String address) {
        if (!GeoProperties.present(properties.googleApiKey())) {
            throw new GeoServiceUnavailableException();
        }
        String query = "address=" + encode(address) + "&components=country:BR&region=br&language=pt-BR&key="
                + encode(properties.googleApiKey());
        HttpRequest request = HttpRequest.newBuilder(properties.googleUrl().resolve("/maps/api/geocode/json?" + query))
                .timeout(GeoHttp.TIMEOUT)
                .GET()
                .build();
        GeoHttp.Answer answer = http.send(SERVICE, request);
        String status = answer.body().path("status").asString("");
        if (answer.status() != 200) {
            throw GeoHttp.refused(SERVICE, answer.status());
        }
        if ("ZERO_RESULTS".equals(status)) {
            return Optional.empty();
        }
        if (!"OK".equals(status)) {
            throw GeoHttp.refused(SERVICE, status);
        }
        JsonNode location = answer.body().path("results").path(0).path("geometry").path("location");
        if (!location.path("lat").isNumber() || !location.path("lng").isNumber()) {
            return Optional.empty();
        }
        return Optional.of(new GeoPoint(location.path("lat").asDouble(), location.path("lng").asDouble()));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
