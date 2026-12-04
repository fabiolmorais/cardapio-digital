package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Os adaptadores de verdade do CEP (ViaCEP), do mapa (Google) e das rotas (OpenRouteService), contra um
 * servidor de mentira na própria máquina: o que mandam e como leem cada resposta.
 */
class LiveGeoAdaptersTest {

    record Seen(String method, String uri, String authorization, String body) {
    }

    private HttpServer server;
    private final AtomicReference<Seen> seen = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String answer = "{}";
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seen.set(new Seen(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private URI url() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    private GeoProperties properties(String googleKey, String orsKey) {
        return new GeoProperties("live", googleKey, orsKey, url(), url(), url());
    }

    private void respond(int newStatus, String body) {
        status = newStatus;
        answer = body;
    }

    @Test
    void viaCepReadsTheStreetAndTellsAnUnknownCode() {
        ViaCepPostalCodes viaCep = new ViaCepPostalCodes(properties(null, null), json);
        respond(200, """
                {"cep":"01310-100","logradouro":"Avenida Paulista","bairro":"Bela Vista","localidade":"São Paulo",
                 "uf":"SP"}""");
        Optional<PostalAddress> found = viaCep.find(new PostalCode("01310-100"));
        assertThat(seen.get().uri()).isEqualTo("/ws/01310100/json/");
        assertThat(found).contains(new PostalAddress(new PostalCode("01310100"), "Avenida Paulista", "Bela Vista",
                "São Paulo", "SP"));

        respond(200, "{\"erro\":\"true\"}");
        assertThat(viaCep.find(new PostalCode("01310100"))).isEmpty();
        respond(400, "<html>Bad Request</html>");
        assertThat(viaCep.find(new PostalCode("01310100"))).isEmpty();
        respond(503, "");
        assertThatThrownBy(() -> viaCep.find(new PostalCode("01310100")))
                .isInstanceOf(GeoServiceUnavailableException.class);
    }

    @Test
    void googleSendsTheAddressInBrazilAndReadsThePoint() {
        GoogleGeocoding google = new GoogleGeocoding(properties("chave-do-google", null), json);
        respond(200, """
                {"status":"OK","results":[{"place_id":"abc",
                 "geometry":{"location":{"lat":-23.5614,"lng":-46.6559},"location_type":"ROOFTOP"}}]}""");
        assertThat(google.locate("Avenida Paulista, 1000, São Paulo - SP, Brasil"))
                .contains(new GeoPoint(-23.5614, -46.6559));
        String uri = seen.get().uri();
        assertThat(uri).startsWith("/maps/api/geocode/json?address=Avenida+Paulista%2C+1000")
                .contains("components=country:BR").contains("language=pt-BR").contains("key=chave-do-google");

        respond(200, "{\"status\":\"ZERO_RESULTS\",\"results\":[]}");
        assertThat(google.locate("Rua que não existe")).isEmpty();
        respond(200, "{\"status\":\"REQUEST_DENIED\",\"error_message\":\"chave inválida\"}");
        assertThatThrownBy(() -> google.locate("Rua A")).isInstanceOf(GeoServiceUnavailableException.class);
        respond(500, "");
        assertThatThrownBy(() -> google.locate("Rua A")).isInstanceOf(GeoServiceUnavailableException.class);
    }

    @Test
    void googleWithoutTheKeyDoesNotCall() {
        GoogleGeocoding google = new GoogleGeocoding(properties("", null), json);
        assertThatThrownBy(() -> google.locate("Rua A")).isInstanceOf(GeoServiceUnavailableException.class);
        assertThat(seen.get()).isNull();
    }

    @Test
    void openRouteServiceSendsTheKeyInTheHeaderAndReadsTheDistance() throws Exception {
        OpenRouteServiceRouting ors = new OpenRouteServiceRouting(properties(null, "chave-do-ors"), json);
        respond(200, "{\"routes\":[{\"summary\":{\"distance\":3210.6,\"duration\":480.2}}]}");
        OptionalInt meters = ors.distanceMeters(new GeoPoint(-23.55, -46.63), new GeoPoint(-23.56, -46.65));
        assertThat(meters).hasValue(3211);
        Seen request = seen.get();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.uri()).isEqualTo("/v2/directions/driving-car");
        assertThat(request.authorization()).isEqualTo("chave-do-ors");
        // O OpenRouteService usa [longitude, latitude].
        assertThat(json.readTree(request.body()).path("coordinates").toString())
                .isEqualTo("[[-46.63,-23.55],[-46.65,-23.56]]");

        respond(404, "{\"error\":{\"code\":2010,\"message\":\"Could not find routable point\"}}");
        assertThat(ors.distanceMeters(new GeoPoint(-23.55, -46.63), new GeoPoint(-24.5, -45.0))).isEmpty();
        respond(403, "{\"error\":\"Access to this API has been disallowed\"}");
        assertThatThrownBy(() -> ors.distanceMeters(new GeoPoint(-23.55, -46.63), new GeoPoint(-23.56, -46.65)))
                .isInstanceOf(GeoServiceUnavailableException.class);
    }

    @Test
    void aServiceThatDoesNotAnswerIsUnavailable() {
        server.stop(0);
        OpenRouteServiceRouting ors = new OpenRouteServiceRouting(properties(null, "chave-do-ors"), json);
        assertThatThrownBy(() -> ors.distanceMeters(new GeoPoint(-23.55, -46.63), new GeoPoint(-23.56, -46.65)))
                .isInstanceOf(GeoServiceUnavailableException.class);
    }
}
