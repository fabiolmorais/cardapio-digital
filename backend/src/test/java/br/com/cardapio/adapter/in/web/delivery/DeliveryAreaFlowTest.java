package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
import br.com.cardapio.application.port.out.security.AccessTokenIssuer;
import br.com.cardapio.application.port.out.security.TokenSubject;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Role;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A entrega (ADR 0016, seções 4 e 5; etapa D2.1): a área do restaurante (o ponto de saída e as faixas)
 * na gestão, e o endereço do cliente no link do delivery, com o CEP, o pino, a distância pela rota e a
 * taxa. O mapa é o simulador local: a rota é a linha reta vezes 1,3.
 */
@IntegrationTest
class DeliveryAreaFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    /** O ponto de saída: o centro do simulador (a Praça da Sé). */
    private static final double LAT = -23.5505;
    private static final double LON = -46.6333;
    /** Duas faixas: até 2 km, R$ 5; até 5 km, R$ 9. */
    private static final String AREA = """
            {"delivers":true,"minimumOrderCents":0,"payOnDelivery":["PIX","CASH"],"origin":{"latitude":%s,"longitude":%s},
             "bands":[{"upToMeters":5000,"feeCents":900},{"upToMeters":2000,"feeCents":500}]}
            """.formatted(LAT, LON);
    private static final String LINES = """
            {"postalCode":"01310-100","street":"Avenida Paulista","number":"1000","complement":"apto 31",
             "neighborhood":"Bela Vista","city":"São Paulo","state":"sp","reference":"Portão azul"}""";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccessTokenIssuer tokenIssuer;

    @Autowired
    ForgetExpiredPinsUseCase forgetExpiredPins;

    record Restaurant(String owner, UUID establishmentId, String slug) {
    }

    private Restaurant sakura;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
        openDelivery(sakura);
    }

    private Restaurant newRestaurant(String name) throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@teste.com";
        send("POST", null, "/api/v1/signup", """
                {"establishmentName":"%s","ownerName":"Marina","document":"11.222.333/0001-81",
                 "whatsapp":"(11) 98765-4321","email":"%s","password":"%s","acceptedTerms":true}
                """.formatted(name, email, PASSWORD));
        MvcTestResult login = send("POST", null, "/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD));
        UUID id = UUID.fromString(json(login, "$.establishment.id"));
        String slug = jdbc.queryForObject("SELECT slug FROM establishment WHERE id = ?", String.class, id);
        return new Restaurant(json(login, "$.accessToken"), id, slug);
    }

    /** Liga o delivery aberto agora (a retirada), de uma hora atrás até daqui a duas. */
    private void openDelivery(Restaurant r) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        assertThat(send("PUT", r.owner(), "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX"],
                 "autoAccept":false,"payOnPickupKnownOnly":false,
                 "hours":[{"day":"%s","opens":"%s","closes":"%s"}]}
                """.formatted(opens.getDayOfWeek(), opens.format(HH_MM), now.plusHours(2).format(HH_MM))))
                .hasStatusOk();
    }

    private String staff(Restaurant restaurant, Role role) throws Exception {
        MvcTestResult added = send("POST", restaurant.owner(), "/api/v1/team-members",
                "{\"name\":\"Pessoa %s\",\"role\":\"%s\",\"pin\":\"258014\"}".formatted(role, role));
        assertThat(added).hasStatus(HttpStatus.CREATED);
        UUID userId = jdbc.queryForObject("SELECT user_id FROM membership WHERE id = ?::uuid", UUID.class,
                json(added, "$.id"));
        return tokenIssuer.issue(new TokenSubject(new UserId(userId), new EstablishmentId(restaurant.establishmentId()),
                role)).value();
    }

    private MvcTestResult send(String method, String token, String uri, String body, Cookie... cookies) {
        var request = switch (method) {
            case "PUT" -> mvc.put().uri(uri);
            case "POST" -> mvc.post().uri(uri);
            case "DELETE" -> mvc.delete().uri(uri);
            default -> mvc.get().uri(uri);
        };
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (cookies.length > 0) {
            request = request.cookie(cookies);
        }
        return request.exchange();
    }

    private static String json(MvcTestResult result, String path) throws Exception {
        return String.valueOf((Object) JsonPath.read(result.getResponse().getContentAsString(), path));
    }

    private static String base(Restaurant r) {
        return "/api/v1/public/delivery/" + r.slug();
    }

    /** Um celular novo a cada teste (o limite de códigos é por celular). */
    private static String newPhone() {
        return "119" + ThreadLocalRandom.current().nextInt(6, 10)
                + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
    }

    /** Pede o código, confirma pela caixa de saída e devolve o cookie do celular identificado. */
    private Cookie identify(Restaurant r, String name) throws Exception {
        String phone = newPhone();
        assertThat(send("POST", null, base(r) + "/phone-codes",
                "{\"phone\":\"%s\",\"name\":\"%s\"}".formatted(phone, name))).hasStatus(HttpStatus.ACCEPTED);
        MvcTestResult outbox = send("GET", null, "/api/v1/dev/outbox?phone=" + phone, null);
        Matcher digits = Pattern.compile("\\b(\\d{6})\\b").matcher(json(outbox, "$[0].text"));
        assertThat(digits.find()).isTrue();
        MvcTestResult confirmed = send("POST", null, base(r) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(phone, digits.group(1)));
        assertThat(confirmed).hasStatusOk();
        return confirmed.getResponse().getCookie(DeliveryCustomerCookie.NAME);
    }

    /** O pino a tantos graus ao norte do ponto de saída (0,01° ≈ 1.112 m em linha reta). */
    private static String pinNorth(double degrees) {
        return "{\"latitude\":%s,\"longitude\":%s}".formatted(LAT + degrees, LON);
    }

    private MvcTestResult addAddress(Restaurant r, Cookie customer, String pin) {
        String body = "{\"address\":%s,\"pin\":%s}".formatted(LINES, pin);
        return customer == null ? send("POST", null, base(r) + "/addresses", body)
                : send("POST", null, base(r) + "/addresses", body, customer);
    }

    @Test
    void theOwnerMarksTheOriginAndTheBands() throws Exception {
        MvcTestResult fresh = send("GET", sakura.owner(), "/api/v1/delivery-settings/area", null);
        assertThat(fresh).hasStatusOk();
        assertThat(json(fresh, "$.delivers")).isEqualTo("false");
        assertThat(json(fresh, "$.bands.length()")).isEqualTo("0");
        assertThat(json(send("GET", null, base(sakura), null), "$.delivers")).isEqualTo("false");

        // O endereço do restaurante vira um ponto aproximado, para o pino começar perto.
        MvcTestResult located = send("POST", sakura.owner(), "/api/v1/delivery-settings/area/locate",
                "{\"address\":\"Rua das Flores, 120, Centro, São Paulo - SP\"}");
        assertThat(located).hasStatusOk();
        assertThat(Double.parseDouble(json(located, "$.latitude"))).isBetween(LAT - 0.03, LAT + 0.03);
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-settings/area/locate",
                "{\"address\":\"Rua Inexistente, 1\"}")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        MvcTestResult saved = send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA);
        assertThat(saved).hasStatusOk();
        assertThat(JsonPath.<List<Integer>>read(saved.getResponse().getContentAsString(), "$.bands[*].upToMeters"))
                .containsExactly(2000, 5000);
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings/area", null), "$.origin.latitude"))
                .isEqualTo(String.valueOf(LAT));
        assertThat(json(send("GET", null, base(sakura), null), "$.delivers")).isEqualTo("true");
    }

    @Test
    void anInvalidAreaIsRefusedWithTheReason() throws Exception {
        MvcTestResult noOrigin = send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                "{\"delivers\":true,\"minimumOrderCents\":0,\"payOnDelivery\":[\"PIX\"],\"bands\":[{\"upToMeters\":2000,\"feeCents\":500}]}");
        assertThat(noOrigin).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(json(noOrigin, "$.detail")).contains("de onde o motoboy sai");
        MvcTestResult noBand = send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                "{\"delivers\":true,\"minimumOrderCents\":0,\"payOnDelivery\":[\"PIX\"],\"origin\":{\"latitude\":-23.5,\"longitude\":-46.6},\"bands\":[]}");
        assertThat(json(noBand, "$.detail")).contains("pelo menos uma faixa");
        MvcTestResult repeated = send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", """
                {"delivers":false,"minimumOrderCents":0,"payOnDelivery":["PIX","CASH"],"bands":[{"upToMeters":2000,"feeCents":500},{"upToMeters":2000,"feeCents":700}]}""");
        assertThat(json(repeated, "$.detail")).contains("mesma distância");
        MvcTestResult noPayment = send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA
                .replace("\"payOnDelivery\":[\"PIX\",\"CASH\"]", "\"payOnDelivery\":[]"));
        assertThat(json(noPayment, "$.detail")).contains("forma de pagamento na entrega");
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                AREA.replace("\"minimumOrderCents\":0", "\"minimumOrderCents\":100001")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                "{\"delivers\":false,\"minimumOrderCents\":0,\"payOnDelivery\":[\"PIX\"],\"bands\":[{\"upToMeters\":60000,\"feeCents\":500}]}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                "{\"delivers\":false,\"minimumOrderCents\":0,\"payOnDelivery\":[\"PIX\"],\"origin\":{\"latitude\":95,\"longitude\":0},\"bands\":[]}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyOwnerAndManagerTouchTheArea() throws Exception {
        String manager = staff(sakura, Role.MANAGER);
        assertThat(send("PUT", manager, "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        for (Role role : List.of(Role.STAFF, Role.KITCHEN)) {
            String token = staff(sakura, role);
            assertThat(send("GET", token, "/api/v1/delivery-settings/area", null)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(send("PUT", token, "/api/v1/delivery-settings/area", AREA)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(send("POST", token, "/api/v1/delivery-settings/area/locate", "{\"address\":\"Rua A, 1\"}"))
                    .hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(send("GET", null, "/api/v1/delivery-settings/area", null)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void thePostalCodeBringsTheStreet() throws Exception {
        MvcTestResult found = send("GET", null, base(sakura) + "/postal-codes/01310-100", null);
        assertThat(found).hasStatusOk();
        assertThat(json(found, "$.street")).isEqualTo("Rua de Teste 100");
        assertThat(json(found, "$.city")).isEqualTo("São Paulo");
        assertThat(json(found, "$.postalCode")).isEqualTo("01310-100");
        assertThat(send("GET", null, base(sakura) + "/postal-codes/99999000", null))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(send("GET", null, base(sakura) + "/postal-codes/123", null)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("GET", null, "/api/v1/public/delivery/nao-existe/postal-codes/01310100", null))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theCustomerSavesAnAddressAndSeesTheFee() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        Cookie joao = identify(sakura, "João");

        // Sem o celular confirmado, nada de endereço.
        assertThat(send("GET", null, base(sakura) + "/addresses", null)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(send("POST", null, base(sakura) + "/addresses/locate", LINES))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(addAddress(sakura, null, pinNorth(0.01))).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        MvcTestResult located = send("POST", null, base(sakura) + "/addresses/locate", LINES, joao);
        assertThat(located).hasStatusOk();
        assertThat(json(located, "$.longitude")).isNotBlank();

        // Perto: 1.112 m em linha reta, 1.446 m pela "rota" do simulador, na primeira faixa.
        MvcTestResult near = addAddress(sakura, joao, pinNorth(0.01));
        assertThat(near).hasStatus(HttpStatus.CREATED);
        assertThat(json(near, "$.status")).isEqualTo("DELIVERS");
        assertThat(json(near, "$.feeCents")).isEqualTo("500");
        assertThat(Integer.parseInt(json(near, "$.distanceMeters"))).isBetween(1400, 1500);
        assertThat(json(near, "$.address.state")).isEqualTo("SP");
        assertThat(json(near, "$.oneLine")).isEqualTo("Avenida Paulista, 1000, apto 31 - Bela Vista, São Paulo/SP");

        // Longe: 7,2 km, fora da última faixa.
        MvcTestResult far = addAddress(sakura, joao, pinNorth(0.05));
        assertThat(json(far, "$.status")).isEqualTo("OUT_OF_AREA");
        assertThat(json(far, "$.feeCents")).isEqualTo("null");

        // O cliente arrasta o pino do longe para perto da segunda faixa: 2,9 km, R$ 9.
        String farId = json(far, "$.id");
        MvcTestResult moved = send("PUT", null, base(sakura) + "/addresses/" + farId + "/pin", pinNorth(0.02), joao);
        assertThat(moved).hasStatusOk();
        assertThat(json(moved, "$.status")).isEqualTo("DELIVERS");
        assertThat(json(moved, "$.feeCents")).isEqualTo("900");

        MvcTestResult list = send("GET", null, base(sakura) + "/addresses", null, joao);
        assertThat(list).hasStatusOk();
        assertThat(JsonPath.<List<String>>read(list.getResponse().getContentAsString(), "$[*].id"))
                .containsExactly(farId, json(near, "$.id"));

        // Removido, some da lista e não muda mais.
        assertThat(send("DELETE", null, base(sakura) + "/addresses/" + farId, null, joao))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(json(send("GET", null, base(sakura) + "/addresses", null, joao), "$.length()")).isEqualTo("1");
        assertThat(send("PUT", null, base(sakura) + "/addresses/" + farId + "/pin", pinNorth(0.01), joao))
                .hasStatus(HttpStatus.NOT_FOUND);
        Integer removedPins = jdbc.queryForObject(
                "SELECT count(*) FROM customer_address WHERE id = ?::uuid AND latitude IS NULL AND NOT active",
                Integer.class, farId);
        assertThat(removedPins).isOne();
    }

    @Test
    void anAddressNotFoundOnTheMapIsRefused() throws Exception {
        Cookie joao = identify(sakura, "João");
        assertThat(send("POST", null, base(sakura) + "/addresses/locate",
                LINES.replace("Avenida Paulista", "Rua Inexistente"), joao))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(send("POST", null, base(sakura) + "/addresses/locate", LINES.replace("\"sp\"", "\"XX\""), joao))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void withoutDeliveryTheAddressSaysOnlyPickup() throws Exception {
        Cookie joao = identify(sakura, "João");
        MvcTestResult saved = addAddress(sakura, joao, pinNorth(0.01));
        assertThat(saved).hasStatus(HttpStatus.CREATED);
        assertThat(json(saved, "$.status")).isEqualTo("NOT_DELIVERING");
        assertThat(json(saved, "$.distanceMeters")).isEqualTo("null");
    }

    @Test
    void movingTheOriginRecalculatesTheDistances() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        Cookie joao = identify(sakura, "João");
        String id = json(addAddress(sakura, joao, pinNorth(0.01)), "$.id");

        // O restaurante muda de lugar: 2,9 km do endereço, segunda faixa.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                AREA.replace(String.valueOf(LAT), String.valueOf(LAT - 0.01)))).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT route_distance_m FROM customer_address WHERE id = ?::uuid",
                Integer.class, id)).isNull();
        MvcTestResult list = send("GET", null, base(sakura) + "/addresses", null, joao);
        assertThat(json(list, "$[0].feeCents")).isEqualTo("900");
        assertThat(jdbc.queryForObject("SELECT route_distance_m FROM customer_address WHERE id = ?::uuid",
                Integer.class, id)).isBetween(2800, 3000);

        // Só a taxa mudou, o ponto não: a distância guardada continua.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                AREA.replace(String.valueOf(LAT), String.valueOf(LAT - 0.01)).replace("900", "1100"))).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT route_distance_m FROM customer_address WHERE id = ?::uuid",
                Integer.class, id)).isNotNull();
        assertThat(json(send("GET", null, base(sakura) + "/addresses", null, joao), "$[0].feeCents"))
                .isEqualTo("1100");
    }

    /** Os termos do Google: o pino vale 30 dias; depois sai, e o cliente confirma de novo. */
    @Test
    void anOldPinMustBeConfirmedAgain() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        Cookie joao = identify(sakura, "João");
        String id = json(addAddress(sakura, joao, pinNorth(0.01)), "$.id");
        jdbc.update("UPDATE customer_address SET pin_confirmed_at = now() - interval '31 days' WHERE id = ?::uuid",
                id);

        MvcTestResult expired = send("GET", null, base(sakura) + "/addresses", null, joao);
        assertThat(json(expired, "$[0].status")).isEqualTo("NEEDS_PIN");
        assertThat(json(expired, "$[0].pin")).isEqualTo("null");

        assertThat(forgetExpiredPins.forgetExpired()).isPositive();
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM customer_address
                 WHERE id = ?::uuid AND latitude IS NULL AND pin_confirmed_at IS NULL AND route_distance_m IS NULL
                   AND street = 'Avenida Paulista' AND active""", Integer.class, id)).isOne();

        MvcTestResult confirmed = send("PUT", null, base(sakura) + "/addresses/" + id + "/pin", pinNorth(0.01), joao);
        assertThat(json(confirmed, "$.status")).isEqualTo("DELIVERS");
        assertThat(json(confirmed, "$.pin.latitude")).isEqualTo(String.valueOf(LAT + 0.01));
    }

    @Test
    void theCustomerHasAtMostTenAddresses() throws Exception {
        Cookie joao = identify(sakura, "João");
        for (int i = 0; i < 10; i++) {
            assertThat(addAddress(sakura, joao, pinNorth(0.001 * i))).hasStatus(HttpStatus.CREATED);
        }
        MvcTestResult eleventh = addAddress(sakura, joao, pinNorth(0.02));
        assertThat(eleventh).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(json(eleventh, "$.detail")).contains("10 endereços");
    }

    /** Separação entre clientes e entre restaurantes: cada um só vê e muda os próprios endereços. */
    @Test
    void nobodyElseSeesOrChangesTheAddress() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        Cookie joao = identify(sakura, "João");
        String id = json(addAddress(sakura, joao, pinNorth(0.01)), "$.id");

        // Outro cliente do mesmo restaurante.
        Cookie maria = identify(sakura, "Maria");
        assertThat(json(send("GET", null, base(sakura) + "/addresses", null, maria), "$.length()")).isEqualTo("0");
        assertThat(send("PUT", null, base(sakura) + "/addresses/" + id + "/pin", pinNorth(0.02), maria))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("DELETE", null, base(sakura) + "/addresses/" + id, null, maria))
                .hasStatus(HttpStatus.NOT_FOUND);

        // Outro restaurante: o cookie do Sakura não vale lá, e o cliente de lá não acha o endereço.
        Restaurant cantina = newRestaurant("Cantina da Ana");
        openDelivery(cantina);
        assertThat(send("PUT", cantina.owner(), "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        assertThat(send("GET", null, base(cantina) + "/addresses", null, joao))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        Cookie ana = identify(cantina, "Ana");
        assertThat(json(send("GET", null, base(cantina) + "/addresses", null, ana), "$.length()")).isEqualTo("0");
        assertThat(send("PUT", null, base(cantina) + "/addresses/" + id + "/pin", pinNorth(0.02), ana))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("DELETE", null, base(cantina) + "/addresses/" + id, null, ana))
                .hasStatus(HttpStatus.NOT_FOUND);

        // A área de um não aparece para o outro, e mudar a de lá não mexe nas distâncias daqui.
        assertThat(send("PUT", cantina.owner(), "/api/v1/delivery-settings/area",
                AREA.replace(String.valueOf(LAT), "-22.9"))).hasStatusOk();
        assertThat(jdbc.queryForObject("SELECT route_distance_m FROM customer_address WHERE id = ?::uuid",
                Integer.class, id)).isNotNull();
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings/area", null), "$.origin.latitude"))
                .isEqualTo(String.valueOf(LAT));

        // Nada mudou para o João.
        MvcTestResult mine = send("GET", null, base(sakura) + "/addresses", null, joao);
        assertThat(json(mine, "$[0].status")).isEqualTo("DELIVERS");
        assertThat(json(mine, "$[0].pin.latitude")).isEqualTo(String.valueOf(LAT + 0.01));
    }
}
