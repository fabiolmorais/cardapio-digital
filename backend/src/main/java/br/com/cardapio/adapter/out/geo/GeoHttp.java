package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * As chamadas HTTP dos serviços de mapa, com o HttpClient do Java (sem SDK, sem dependência nova). Nunca
 * registra o endereço, as coordenadas nem a chave (o endereço é dado pessoal): só o serviço e o status.
 */
final class GeoHttp {

    private static final Logger log = LoggerFactory.getLogger(GeoHttp.class);
    static final Duration TIMEOUT = Duration.ofSeconds(8);

    record Answer(int status, JsonNode body) {
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final JsonMapper json;

    GeoHttp(JsonMapper json) {
        this.json = json;
    }

    /** A resposta com o corpo em JSON; sem resposta (rede, tempo), o serviço está indisponível. */
    Answer send(String service, HttpRequest request) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode body;
            try {
                body = json.readTree(response.body());
            } catch (RuntimeException e) {
                body = json.missingNode();
            }
            return new Answer(response.statusCode(), body);
        } catch (IOException e) {
            log.warn("{} não respondeu", service);
            throw new GeoServiceUnavailableException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeoServiceUnavailableException();
        }
    }

    static GeoServiceUnavailableException refused(String service, Object status) {
        log.warn("{} recusou a consulta: {}", service, status);
        return new GeoServiceUnavailableException();
    }
}
