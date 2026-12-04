package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * A distância pelas ruas pelo OpenRouteService (ADR 0016, seção 4), com os dados do mapa aberto
 * (OpenStreetMap), cuja licença permite guardar o resultado. De carro: o serviço não tem o perfil de
 * moto, e a diferença fica dentro da folga das faixas. A chave vai no cabeçalho, não no endereço.
 */
@Component
@ConditionalOnProperty(prefix = "app.geo", name = "provider", havingValue = "live")
@EnableConfigurationProperties(GeoProperties.class)
class OpenRouteServiceRouting implements RoutingPort {

    private static final String SERVICE = "OpenRouteService";
    /** "Não achou um ponto com rua perto" e "não há rota entre os pontos". */
    private static final List<Integer> NO_ROUTE_CODES = List.of(2009, 2010);

    private final GeoProperties properties;
    private final JsonMapper json;
    private final GeoHttp http;

    OpenRouteServiceRouting(GeoProperties properties, JsonMapper json) {
        this.properties = properties;
        this.json = json;
        this.http = new GeoHttp(json);
    }

    @Override
    public OptionalInt distanceMeters(GeoPoint from, GeoPoint to) {
        if (!GeoProperties.present(properties.openRouteServiceApiKey())) {
            throw new GeoServiceUnavailableException();
        }
        String body = json.writeValueAsString(Map.of("coordinates", List.of(
                List.of(from.longitude(), from.latitude()), List.of(to.longitude(), to.latitude()))));
        HttpRequest request = HttpRequest.newBuilder(
                        properties.openRouteServiceUrl().resolve("/v2/directions/driving-car"))
                .timeout(GeoHttp.TIMEOUT)
                .header("Authorization", properties.openRouteServiceApiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        GeoHttp.Answer answer = http.send(SERVICE, request);
        if (answer.status() != 200) {
            if (NO_ROUTE_CODES.contains(answer.body().path("error").path("code").asInt(0))) {
                return OptionalInt.empty();
            }
            throw GeoHttp.refused(SERVICE, answer.status());
        }
        JsonNode distance = answer.body().path("routes").path(0).path("summary").path("distance");
        if (!distance.isNumber()) {
            // Origem e destino no mesmo ponto: o resumo vem sem a distância.
            return answer.body().path("routes").path(0).isMissingNode() ? OptionalInt.empty() : OptionalInt.of(0);
        }
        return OptionalInt.of((int) Math.round(distance.asDouble()));
    }
}
