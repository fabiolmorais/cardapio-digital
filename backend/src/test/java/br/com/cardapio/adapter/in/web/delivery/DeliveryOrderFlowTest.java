package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O pedido de entrega (ADR 0016, seções 2, 4 e 5; etapa D2.2): o pedido mínimo, a taxa da faixa, o
 * troco sobre os itens mais a taxa, as formas de pagamento na entrega e a cópia do endereço no pedido,
 * que o painel e a página do pedido mostram. O mapa é o simulador local: a rota é a linha reta vezes 1,3.
 */
@IntegrationTest
class DeliveryOrderFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    /** O ponto de saída: o centro do simulador (a Praça da Sé). */
    private static final double LAT = -23.5505;
    private static final double LON = -46.6333;
    /** Até 2 km, R$ 5; até 5 km, R$ 9; pedido mínimo de R$ 30; na entrega, Pix ou dinheiro. */
    private static final String AREA = """
            {"delivers":true,"minimumOrderCents":3000,"payOnDelivery":["PIX","CASH"],
             "origin":{"latitude":%s,"longitude":%s},
             "bands":[{"upToMeters":2000,"feeCents":500},{"upToMeters":5000,"feeCents":900}]}
            """.formatted(LAT, LON);
    private static final String LINES = """
            {"postalCode":"01310-100","street":"Avenida Paulista","number":"1000","complement":"apto 31",
             "neighborhood":"Bela Vista","city":"São Paulo","state":"SP","reference":"Portão azul"}""";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ForgetExpiredPinsUseCase forgetExpiredPins;

    record Restaurant(String owner, UUID establishmentId, String slug, UUID guioza) {
    }

    private Restaurant sakura;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
    }

    private Restaurant newRestaurant(String name) throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@teste.com";
        send("POST", null, "/api/v1/signup", """
                {"establishmentName":"%s","ownerName":"Marina","document":"11.222.333/0001-81",
                 "whatsapp":"(11) 98765-4321","email":"%s","password":"%s","acceptedTerms":true}
                """.formatted(name, email, PASSWORD));
        MvcTestResult login = send("POST", null, "/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD));
        String owner = json(login, "$.accessToken");
        UUID id = UUID.fromString(json(login, "$.establishment.id"));
        String slug = jdbc.queryForObject("SELECT slug FROM establishment WHERE id = ?", String.class, id);
        String category = json(send("POST", owner, "/api/v1/menu-categories", "{\"name\":\"Japonês\"}"), "$.id");
        MvcTestResult guioza = send("POST", owner, "/api/v1/products", """
                {"categoryId":"%s","name":"Guioza","priceCents":2990,"featured":false,"available":true}
                """.formatted(category));
        assertThat(guioza).hasStatus(HttpStatus.CREATED);
        // Ligado, aberto agora (de uma hora atrás até daqui a duas), e entregando.
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        assertThat(send("PUT", owner, "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX"],
                 "autoAccept":false,"payOnPickupKnownOnly":false,
                 "hours":[{"day":"%s","opens":"%s","closes":"%s"}]}
                """.formatted(opens.getDayOfWeek(), opens.format(HH_MM), now.plusHours(2).format(HH_MM))))
                .hasStatusOk();
        assertThat(send("PUT", owner, "/api/v1/delivery-settings/area", AREA)).hasStatusOk();
        return new Restaurant(owner, id, slug, UUID.fromString(json(guioza, "$.id")));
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

    /** Pede o código, confirma pela caixa de saída e devolve o cookie do celular identificado. */
    private Cookie identify(Restaurant r, String name) throws Exception {
        String phone = "119" + ThreadLocalRandom.current().nextInt(6, 10)
                + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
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

    /** Salva o endereço com o pino a tantos graus ao norte do ponto de saída (0,01° ≈ 1.112 m). */
    private String address(Restaurant r, Cookie customer, double degreesNorth) throws Exception {
        MvcTestResult added = send("POST", null, base(r) + "/addresses",
                "{\"address\":%s,\"pin\":{\"latitude\":%s,\"longitude\":%s}}".formatted(LINES, LAT + degreesNorth, LON),
                customer);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        return json(added, "$.id");
    }

    private MvcTestResult order(Restaurant r, Cookie customer, String addressId, int quantity, String payment,
                                Long changeFor) {
        return send("POST", null, base(r) + "/orders", """
                {"kind":"DELIVERY","addressId":%s,"items":[{"productId":"%s","quantity":%d}],"payment":"%s"%s}
                """.formatted(addressId == null ? "null" : "\"" + addressId + "\"", r.guioza(), quantity, payment,
                changeFor == null ? "" : ",\"changeForCents\":" + changeFor), customer);
    }

    @Test
    void theStorefrontShowsTheMinimumAndThePaymentsOnDelivery() throws Exception {
        MvcTestResult link = send("GET", null, base(sakura), null);
        assertThat(json(link, "$.delivers")).isEqualTo("true");
        assertThat(json(link, "$.minimumOrderCents")).isEqualTo("3000");
        assertThat(JsonPath.<List<String>>read(link.getResponse().getContentAsString(), "$.payOnDelivery"))
                .containsExactly("PIX", "CASH");
        // Na gestão, os mesmos valores voltam.
        MvcTestResult area = send("GET", sakura.owner(), "/api/v1/delivery-settings/area", null);
        assertThat(json(area, "$.minimumOrderCents")).isEqualTo("3000");
    }

    @Test
    void theDeliveryOrderCopiesTheAddressAndChargesTheFee() throws Exception {
        Cookie joao = identify(sakura, "João");
        // 0,02° ao norte: 2.224 m em linha reta, 2.891 m pela rota do simulador; a faixa de até 5 km.
        String address = address(sakura, joao, 0.02);

        // Um guioza (R$ 29,90) não chega ao mínimo de R$ 30.
        MvcTestResult below = order(sakura, joao, address, 1, "PIX", null);
        assertThat(below).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(json(below, "$.detail")).contains("pedido mínimo para entrega é de R$ 30,00");
        // O cartão não vai com o motoboy deste restaurante.
        assertThat(order(sakura, joao, address, 2, "CARD", null)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        // O troco é sobre os itens mais a taxa: R$ 59,80 + R$ 9,00 = R$ 68,80.
        MvcTestResult shortChange = order(sakura, joao, address, 2, "CASH", 6000L);
        assertThat(json(shortChange, "$.detail")).contains("acima do total");

        MvcTestResult placed = order(sakura, joao, address, 2, "CASH", 10000L);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");

        // A página do pedido: o endereço, a taxa e o total com a taxa.
        MvcTestResult page = send("GET", null, "/api/v1/public/delivery-orders/" + token, null);
        assertThat(page).hasStatusOk();
        assertThat(json(page, "$.kind")).isEqualTo("DELIVERY");
        assertThat(json(page, "$.deliveryAddress"))
                .isEqualTo("Avenida Paulista, 1000, apto 31 - Bela Vista, São Paulo/SP");
        assertThat(json(page, "$.addressReference")).isEqualTo("Portão azul");
        assertThat(json(page, "$.deliveryFeeCents")).isEqualTo("900");
        assertThat(json(page, "$.totalCents")).isEqualTo("6880");

        // O painel: o endereço, a distância e o que cobrar.
        MvcTestResult board = send("GET", sakura.owner(), "/api/v1/delivery-orders", null);
        assertThat(board).hasStatusOk();
        Map<String, Object> order = JsonPath.read(board.getResponse().getContentAsString(), "$.orders[0]");
        assertThat(order).containsEntry("kind", "DELIVERY").containsEntry("deliveryFeeCents", 900)
                .containsEntry("totalCents", 6880).containsEntry("changeForCents", 10000);
        assertThat(json(board, "$.orders[0].destination.address")).startsWith("Avenida Paulista, 1000");
        assertThat(Integer.parseInt(json(board, "$.orders[0].destination.distanceMeters"))).isBetween(2800, 3000);

        // A comanda fica no lugar Delivery, com o nome de quem recebe.
        assertThat(jdbc.queryForObject("""
                SELECT t.channel FROM delivery_order d JOIN tab t ON t.id = d.tab_id WHERE d.public_token = ?""",
                String.class, token)).isEqualTo("DELIVERY");
    }

    @Test
    void theDeliveryIsRefusedWhenTheAddressDoesNotWork() throws Exception {
        Cookie ana = identify(sakura, "Ana");
        // Sem o endereço.
        assertThat(order(sakura, ana, null, 2, "PIX", null)).hasStatus(HttpStatus.BAD_REQUEST);
        // 0,05° ao norte: 7,2 km pela rota, fora da última faixa (5 km).
        MvcTestResult far = order(sakura, ana, address(sakura, ana, 0.05), 2, "PIX", null);
        assertThat(far).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(json(far, "$.detail")).contains("fora da área de entrega");
        // O pino de mais de 30 dias precisa ser confirmado de novo.
        String old = address(sakura, ana, 0.01);
        jdbc.update("UPDATE customer_address SET pin_confirmed_at = now() - interval '31 days' WHERE id = ?::uuid",
                old);
        MvcTestResult expired = order(sakura, ana, old, 2, "PIX", null);
        assertThat(expired).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(json(expired, "$.detail")).contains("Confirme no mapa");
        // O restaurante parou de entregar: só a retirada.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area",
                AREA.replace("\"delivers\":true", "\"delivers\":false"))).hasStatusOk();
        MvcTestResult closed = order(sakura, ana, address(sakura, ana, 0.01), 2, "PIX", null);
        assertThat(json(closed, "$.detail")).contains("só retirada");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delivery_order WHERE establishment_id = ?",
                Integer.class, sakura.establishmentId())).isZero();
    }

    @Test
    void theAddressOfAnotherCustomerOrRestaurantIsNotFound() throws Exception {
        Cookie joao = identify(sakura, "João");
        Cookie ana = identify(sakura, "Ana");
        String joaosAddress = address(sakura, joao, 0.01);
        assertThat(order(sakura, ana, joaosAddress, 2, "PIX", null)).hasStatus(HttpStatus.NOT_FOUND);

        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        Cookie tanukiCustomer = identify(tanuki, "Ana");
        assertThat(order(tanuki, tanukiCustomer, joaosAddress, 2, "PIX", null)).hasStatus(HttpStatus.NOT_FOUND);
        // O cliente de um restaurante não vale no outro.
        assertThat(order(tanuki, joao, address(tanuki, tanukiCustomer, 0.01), 2, "PIX", null))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void thePointOfTheOrderIsForgottenAfter30DaysButTheAddressStays() throws Exception {
        Cookie joao = identify(sakura, "João");
        MvcTestResult placed = order(sakura, joao, address(sakura, joao, 0.01), 2, "PIX", null);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");
        jdbc.update("UPDATE delivery_order SET placed_at = now() - interval '31 days' WHERE public_token = ?", token);

        forgetExpiredPins.forgetExpired();

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT latitude, address_text, distance_m FROM delivery_order WHERE public_token = ?", token);
        assertThat(row.get("latitude")).isNull();
        assertThat((String) row.get("address_text")).startsWith("Avenida Paulista, 1000");
        assertThat(row.get("distance_m")).isNotNull();
        assertThat(send("GET", null, "/api/v1/public/delivery-orders/" + token, null)).hasStatusOk();
    }

    /** Aceita e a cozinha termina todos os itens (pela API, como a tela da cozinha faria). */
    private void acceptAndCook(Restaurant r, String deliveryOrderId) throws Exception {
        assertThat(send("POST", r.owner(), "/api/v1/delivery-orders/" + deliveryOrderId + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NO_CONTENT);
        MvcTestResult queue = send("GET", r.owner(), "/api/v1/order-items", null);
        for (String item : JsonPath.<List<String>>read(queue.getResponse().getContentAsString(), "$.content[*].id")) {
            assertThat(send("POST", r.owner(), "/api/v1/order-items/" + item + "/ready", null))
                    .hasStatus(HttpStatus.NO_CONTENT);
        }
    }

    private String idOf(String token) {
        return jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class, token)
                .toString();
    }

    @Test
    void theOrderLeavesWithTheCourierAndTheTabClosesWithTheFee() throws Exception {
        Cookie joao = identify(sakura, "João");
        String token = json(order(sakura, joao, address(sakura, joao, 0.02), 2, "CASH", 10000L), "$.token");
        String id = idOf(token);
        String orders = "/api/v1/delivery-orders/";

        // Antes de ficar pronto, não sai; e não se entrega o que não saiu.
        assertThat(send("POST", sakura.owner(), orders + id + "/dispatch", null)).hasStatus(HttpStatus.CONFLICT);
        acceptAndCook(sakura, id);
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-orders", null), "$.orders[0].status")).isEqualTo("READY");
        assertThat(send("POST", sakura.owner(), orders + id + "/deliver", null)).hasStatus(HttpStatus.CONFLICT);
        // A retirada não vale para a entrega.
        assertThat(send("POST", sakura.owner(), orders + id + "/pickup", null)).hasStatus(HttpStatus.CONFLICT);

        assertThat(send("POST", sakura.owner(), orders + id + "/dispatch", null)).hasStatus(HttpStatus.NO_CONTENT);
        MvcTestResult board = send("GET", sakura.owner(), "/api/v1/delivery-orders", null);
        assertThat(json(board, "$.orders[0].status")).isEqualTo("OUT_FOR_DELIVERY");
        assertThat(json(board, "$.orders[0].dispatchedAt")).isNotEqualTo("null");
        MvcTestResult page = send("GET", null, "/api/v1/public/delivery-orders/" + token, null);
        assertThat(json(page, "$.status")).isEqualTo("OUT_FOR_DELIVERY");
        assertThat(json(page, "$.dispatchedAt")).isNotEqualTo("null");
        // Os itens saíram da cozinha com o motoboy.
        assertThat(json(send("GET", sakura.owner(), "/api/v1/order-items", null), "$.totalElements")).isEqualTo("0");
        // Sair de novo, não.
        assertThat(send("POST", sakura.owner(), orders + id + "/dispatch", null)).hasStatus(HttpStatus.CONFLICT);

        assertThat(send("POST", sakura.owner(), orders + id + "/deliver", null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(JsonPath.<List<Object>>read(send("GET", sakura.owner(), "/api/v1/delivery-orders", null).getResponse()
                .getContentAsString(), "$.orders")).isEmpty();
        assertThat(json(send("GET", null, "/api/v1/public/delivery-orders/" + token, null), "$.status"))
                .isEqualTo("DELIVERED");
        // A comanda fecha com os itens (R$ 59,80) e a taxa (R$ 9,00), no dinheiro.
        Map<String, Object> tab = jdbc.queryForMap("SELECT t.status, t.total_cents, t.payment_method"
                + " FROM delivery_order d JOIN tab t ON t.id = d.tab_id WHERE d.public_token = ?", token);
        assertThat(tab).containsEntry("status", "CLOSED").containsEntry("total_cents", 6880L)
                .containsEntry("payment_method", "CASH");
        // O próximo pedido do João mostra que ele já recebeu um.
        assertThat(order(sakura, joao, address(sakura, joao, 0.02), 2, "PIX", null)).hasStatus(HttpStatus.CREATED);
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-orders", null), "$.orders[0].finishedOrders")).isEqualTo("1");
    }

    @Test
    void anotherRestaurantCannotDispatchNorDeliver() throws Exception {
        Cookie joao = identify(sakura, "João");
        String id = idOf(json(order(sakura, joao, address(sakura, joao, 0.01), 2, "PIX", null), "$.token"));
        acceptAndCook(sakura, id);
        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        assertThat(send("POST", tanuki.owner(), "/api/v1/delivery-orders/" + id + "/dispatch", null))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + id + "/dispatch", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(send("POST", tanuki.owner(), "/api/v1/delivery-orders/" + id + "/deliver", null))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-orders", null), "$.orders[0].status"))
                .isEqualTo("OUT_FOR_DELIVERY");
    }
}
