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
        for (String item : JsonPath.<List<String>>read(queue.getResponse().getContentAsString(),
                "$.content[?(@.status != 'READY')].id")) {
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

    // A viagem do entregador (RF47, etapa D3.2)

    private static final String TRIPS = "/api/v1/delivery-trips";

    private String teamMember(Restaurant r, String name, String role) throws Exception {
        MvcTestResult added = send("POST", r.owner(), "/api/v1/team-members",
                "{\"name\":\"%s\",\"role\":\"%s\",\"pin\":\"471203\"}".formatted(name, role));
        assertThat(added).hasStatus(HttpStatus.CREATED);
        return json(added, "$.id");
    }

    /** Um pedido de entrega de um cliente novo, aceito e com a cozinha pronta. */
    private String readyOrder(Restaurant r, String customer) throws Exception {
        Cookie cookie = identify(r, customer);
        String id = idOf(json(order(r, cookie, address(r, cookie, 0.01), 2, "PIX", null), "$.token"));
        acceptAndCook(r, id);
        return id;
    }

    private MvcTestResult trip(Restaurant r, String courierId, String... stops) {
        return send("POST", r.owner(), TRIPS, "{\"courierId\":\"%s\",\"stops\":[%s]}".formatted(courierId,
                String.join(",", java.util.Arrays.stream(stops).map(s -> "\"" + s + "\"").toList())));
    }

    private MvcTestResult deliveryBoard(Restaurant r) {
        return send("GET", r.owner(), "/api/v1/delivery-orders", null);
    }

    @Test
    void theTripLeavesAtOnceInTheOrderOfTheStopsAndFinishesAtTheLastOne() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String carlos = teamMember(sakura, "Carlos", "COURIER");
        teamMember(sakura, "Kenji", "STAFF");
        String ana = readyOrder(sakura, "Ana");
        String bruno = readyOrder(sakura, "Bruno");
        String carla = readyOrder(sakura, "Carla");

        // Os entregadores ativos, por nome, todos no restaurante (o garçom não entra).
        MvcTestResult before = deliveryBoard(sakura);
        assertThat(JsonPath.<List<String>>read(before.getResponse().getContentAsString(), "$.couriers[*].name"))
                .containsExactly("Carlos", "Diego");
        assertThat(JsonPath.<List<Object>>read(before.getResponse().getContentAsString(), "$.couriers[*].tripId"))
                .containsOnlyNulls();
        assertThat(JsonPath.<List<Object>>read(before.getResponse().getContentAsString(), "$.trips")).isEmpty();

        // O Diego leva o Bruno primeiro e depois a Ana; a Carla fica.
        MvcTestResult created = trip(sakura, diego, bruno, ana);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String tripId = json(created, "$.id");
        MvcTestResult board = deliveryBoard(sakura);
        String body = board.getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(body, "$.orders[?(@.status == 'OUT_FOR_DELIVERY')].id"))
                .containsExactlyInAnyOrder(ana, bruno);
        assertThat(JsonPath.<List<String>>read(body, "$.orders[?(@.status == 'READY')].id")).containsExactly(carla);
        assertThat(json(board, "$.trips[0].id")).isEqualTo(tripId);
        assertThat(json(board, "$.trips[0].courierName")).isEqualTo("Diego");
        assertThat(JsonPath.<List<String>>read(body, "$.trips[0].stops[*].id")).containsExactly(bruno, ana);
        assertThat(JsonPath.<List<String>>read(body, "$.trips[0].stops[*].customerName"))
                .containsExactly("Bruno", "Ana");
        assertThat(JsonPath.<List<String>>read(body, "$.couriers[?(@.name == 'Diego')].tripId"))
                .containsExactly(tripId);
        assertThat(JsonPath.<List<Object>>read(body, "$.couriers[?(@.name == 'Carlos')].tripId")).containsOnlyNulls();
        // Cada cliente vê que saiu, como no "Saiu para entrega" de um pedido só.
        String token = jdbc.queryForObject("SELECT public_token FROM delivery_order WHERE id = ?::uuid", String.class,
                ana);
        assertThat(json(send("GET", null, "/api/v1/public/delivery-orders/" + token, null), "$.status"))
                .isEqualTo("OUT_FOR_DELIVERY");

        // Na rua, o Diego não sai em outra viagem; o pedido que já saiu também não sai de novo.
        assertThat(trip(sakura, diego, carla)).hasStatus(HttpStatus.CONFLICT);
        assertThat(trip(sakura, carlos, ana)).hasStatus(HttpStatus.CONFLICT);

        // O Bruno recebe: a viagem continua, com a parada entregue e a hora.
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + bruno + "/deliver", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        board = deliveryBoard(sakura);
        assertThat(json(board, "$.trips[0].stops[0].status")).isEqualTo("DELIVERED");
        assertThat(json(board, "$.trips[0].stops[0].finishedAt")).isNotEqualTo("null");
        assertThat(json(board, "$.trips[0].stops[1].status")).isEqualTo("OUT_FOR_DELIVERY");

        // A Ana recebe: a última parada termina a viagem, e o Diego fica livre.
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + ana + "/deliver", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        body = deliveryBoard(sakura).getResponse().getContentAsString();
        assertThat(JsonPath.<List<Object>>read(body, "$.trips")).isEmpty();
        assertThat(JsonPath.<List<Object>>read(body, "$.couriers[*].tripId")).containsOnlyNulls();
        assertThat(jdbc.queryForObject("SELECT status FROM delivery_trip WHERE id = ?::uuid", String.class, tripId))
                .isEqualTo("FINISHED");
        assertThat(trip(sakura, diego, carla)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theTripTakesOnlyReadyDeliveryOrdersAndACourier() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String kenji = teamMember(sakura, "Kenji", "STAFF");
        String ana = readyOrder(sakura, "Ana");
        Cookie bruno = identify(sakura, "Bruno");
        String cooking = idOf(json(order(sakura, bruno, address(sakura, bruno, 0.01), 2, "PIX", null), "$.token"));

        assertThat(trip(sakura, kenji, ana)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(trip(sakura, diego)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(trip(sakura, diego, ana, ana)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(trip(sakura, diego, ana, cooking)).hasStatus(HttpStatus.CONFLICT);
        // Nada saiu: a viagem é tudo ou nada.
        assertThat(JsonPath.<List<String>>read(deliveryBoard(sakura).getResponse().getContentAsString(),
                "$.orders[?(@.status == 'OUT_FOR_DELIVERY')].id")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delivery_trip WHERE establishment_id = ?", Long.class,
                sakura.establishmentId())).isZero();
    }

    @Test
    void anotherRestaurantCannotUseTheCourierNorTheOrdersAndSeesNoTrip() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String ana = readyOrder(sakura, "Ana");
        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        String hiro = teamMember(tanuki, "Hiro", "COURIER");
        String lia = readyOrder(tanuki, "Lia");

        // O entregador e o pedido de outro restaurante não existem aqui.
        assertThat(trip(tanuki, diego, lia)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(trip(tanuki, hiro, ana)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(trip(sakura, hiro, ana)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(trip(sakura, diego, ana, lia)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(trip(sakura, diego, ana)).hasStatus(HttpStatus.CREATED);
        String tanukiBoard = deliveryBoard(tanuki).getResponse().getContentAsString();
        assertThat(JsonPath.<List<Object>>read(tanukiBoard, "$.trips")).isEmpty();
        assertThat(JsonPath.<List<String>>read(tanukiBoard, "$.couriers[*].name")).containsExactly("Hiro");
    }

    // O app do entregador (RF47, etapa D3.3)

    /** Vincula um celular de entregador ao restaurante e entra com o PIN: devolve o token de acesso. */
    private String courierLogin(Restaurant r, String memberId) throws Exception {
        MvcTestResult started = send("POST", null, "/api/v1/device-pairings", "");
        assertThat(send("POST", r.owner(), "/api/v1/devices", """
                {"code":"%s","name":"Celular","type":"COURIER"}""".formatted(json(started, "$.code"))))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult claimed = send("POST", null, "/api/v1/device-pairings/" + json(started, "$.id") + "/claim",
                "{\"secret\":\"%s\"}".formatted(json(started, "$.secret")));
        String deviceId = json(claimed, "$.device.id");
        MvcTestResult login = send("POST", null, "/api/v1/auth/pin",
                "{\"memberId\":\"%s\",\"pin\":\"471203\",\"courierDeviceId\":\"%s\"}".formatted(memberId,
                        deviceId), claimed.getResponse().getCookie("courier_" + deviceId));
        assertThat(login).hasStatusOk();
        return json(login, "$.accessToken");
    }

    private MvcTestResult courierDeliveries(String token) {
        return send("GET", token, "/api/v1/courier/deliveries", null);
    }

    private MvcTestResult courierDelivers(String token, String stop) {
        return send("POST", token, "/api/v1/courier/stops/" + stop + "/deliver", null);
    }

    /** Liga (ou desliga) a opção de o entregador montar a viagem, pela tela de configurações. */
    private void courierAssembles(Restaurant r, boolean on) throws Exception {
        String current = send("GET", r.owner(), "/api/v1/delivery-settings", null).getResponse()
                .getContentAsString();
        assertThat(send("PUT", r.owner(), "/api/v1/delivery-settings",
                current.replace("\"courierAssembles\":" + !on, "\"courierAssembles\":" + on))).hasStatusOk();
    }

    @Test
    void theCourierSeesOnlyHisTripAndDeliversEachStop() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String carlos = teamMember(sakura, "Carlos", "COURIER");
        String diegoToken = courierLogin(sakura, diego);
        String carlosToken = courierLogin(sakura, carlos);
        String ana = readyOrder(sakura, "Ana");
        String bruno = readyOrder(sakura, "Bruno");
        assertThat(trip(sakura, diego, bruno, ana)).hasStatus(HttpStatus.CREATED);

        // O Diego vê a viagem dele, com o que precisa na porta.
        MvcTestResult mine = courierDeliveries(diegoToken);
        assertThat(mine).hasStatusOk();
        String body = mine.getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(body, "$.trip.stops[*].id")).containsExactly(bruno, ana);
        assertThat(json(mine, "$.trip.stops[0].customerName")).isEqualTo("Bruno");
        assertThat(json(mine, "$.trip.stops[0].address")).startsWith("Avenida Paulista, 1000");
        assertThat(json(mine, "$.trip.stops[0].reference")).isEqualTo("Portão azul");
        assertThat(json(mine, "$.trip.stops[0].customerPhone")).matches("119\\d{8}");
        assertThat(json(mine, "$.trip.stops[0].latitude")).isNotEqualTo("null");
        assertThat(json(mine, "$.trip.stops[0].payment")).isEqualTo("PIX");
        // Dois guiozas (R$ 59,80) mais a taxa da primeira faixa (R$ 5,00).
        assertThat(json(mine, "$.trip.stops[0].totalCents")).isEqualTo("6480");
        assertThat(json(mine, "$.canAssemble")).isEqualTo("false");
        assertThat(JsonPath.<List<Object>>read(body, "$.ready")).isEmpty();

        // O Carlos não vê a viagem do Diego, nem marca a entrega dela.
        assertThat(json(courierDeliveries(carlosToken), "$.trip")).isEqualTo("null");
        assertThat(courierDelivers(carlosToken, bruno)).hasStatus(HttpStatus.NOT_FOUND);
        // As telas do entregador são só do entregador; o painel não é dele.
        assertThat(courierDeliveries(sakura.owner())).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(send("GET", diegoToken, "/api/v1/delivery-orders", null)).hasStatus(HttpStatus.FORBIDDEN);

        // O Bruno recebe: a parada fica só com a hora.
        assertThat(courierDelivers(diegoToken, bruno)).hasStatus(HttpStatus.NO_CONTENT);
        mine = courierDeliveries(diegoToken);
        assertThat(json(mine, "$.trip.stops[0].status")).isEqualTo("DELIVERED");
        assertThat(json(mine, "$.trip.stops[0].finishedAt")).isNotEqualTo("null");
        assertThat(json(mine, "$.trip.stops[0].address")).isEqualTo("null");
        assertThat(json(mine, "$.trip.stops[0].customerPhone")).isEqualTo("null");
        assertThat(courierDelivers(diegoToken, bruno)).hasStatus(HttpStatus.CONFLICT);
        // A comanda fecha com a taxa, como no painel.
        assertThat(jdbc.queryForObject("SELECT t.status FROM delivery_order d JOIN tab t ON t.id = d.tab_id"
                + " WHERE d.id = ?::uuid", String.class, bruno)).isEqualTo("CLOSED");

        // A Ana recebe: a viagem termina.
        assertThat(courierDelivers(diegoToken, ana)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(json(courierDeliveries(diegoToken), "$.trip")).isEqualTo("null");
        assertThat(JsonPath.<List<Object>>read(deliveryBoard(sakura).getResponse().getContentAsString(), "$.trips"))
                .isEmpty();
    }

    @Test
    void theCourierAssemblesHisTripOnlyWhenTheRestaurantAllows() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String diegoToken = courierLogin(sakura, diego);
        String ana = readyOrder(sakura, "Ana");
        String bruno = readyOrder(sakura, "Bruno");

        // Desligado (o padrão): ele não vê os prontos nem monta a viagem.
        MvcTestResult off = courierDeliveries(diegoToken);
        assertThat(json(off, "$.canAssemble")).isEqualTo("false");
        assertThat(JsonPath.<List<Object>>read(off.getResponse().getContentAsString(), "$.ready")).isEmpty();
        assertThat(send("POST", diegoToken, "/api/v1/courier/trips", "{\"stops\":[\"%s\"]}".formatted(ana)))
                .hasStatus(HttpStatus.CONFLICT);

        courierAssembles(sakura, true);
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings", null), "$.courierAssembles"))
                .isEqualTo("true");
        MvcTestResult on = courierDeliveries(diegoToken);
        assertThat(json(on, "$.canAssemble")).isEqualTo("true");
        // Do mais antigo ao mais novo.
        assertThat(JsonPath.<List<String>>read(on.getResponse().getContentAsString(), "$.ready[*].id"))
                .containsExactly(ana, bruno);
        assertThat(json(on, "$.ready[0].address")).startsWith("Avenida Paulista, 1000");

        MvcTestResult created = send("POST", diegoToken, "/api/v1/courier/trips",
                "{\"stops\":[\"%s\"]}".formatted(bruno));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        MvcTestResult mine = courierDeliveries(diegoToken);
        assertThat(JsonPath.<List<String>>read(mine.getResponse().getContentAsString(), "$.trip.stops[*].id"))
                .containsExactly(bruno);
        assertThat(JsonPath.<List<Object>>read(mine.getResponse().getContentAsString(), "$.ready")).isEmpty();
        // O painel vê a viagem que ele montou, no nome dele.
        assertThat(json(deliveryBoard(sakura), "$.trips[0].courierName")).isEqualTo("Diego");
        // Na rua, ele não sai de novo.
        assertThat(send("POST", diegoToken, "/api/v1/courier/trips", "{\"stops\":[\"%s\"]}".formatted(ana)))
                .hasStatus(HttpStatus.CONFLICT);
        // Salvar as configurações sem o campo não desliga a opção.
        String saved = send("GET", sakura.owner(), "/api/v1/delivery-settings", null).getResponse().getContentAsString();
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings",
                saved.replace(",\"courierAssembles\":true", ""))).hasStatusOk();
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings", null), "$.courierAssembles"))
                .isEqualTo("true");
    }

    @Test
    void theCourierOfAnotherRestaurantSeesAndTouchesNothingHere() throws Exception {
        String diego = teamMember(sakura, "Diego", "COURIER");
        String ana = readyOrder(sakura, "Ana");
        String bruno = readyOrder(sakura, "Bruno");
        assertThat(trip(sakura, diego, ana)).hasStatus(HttpStatus.CREATED);
        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        courierAssembles(tanuki, true);
        String hiroToken = courierLogin(tanuki, teamMember(tanuki, "Hiro", "COURIER"));

        MvcTestResult there = courierDeliveries(hiroToken);
        assertThat(json(there, "$.trip")).isEqualTo("null");
        assertThat(JsonPath.<List<Object>>read(there.getResponse().getContentAsString(), "$.ready")).isEmpty();
        assertThat(courierDelivers(hiroToken, ana)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("POST", hiroToken, "/api/v1/courier/trips", "{\"stops\":[\"%s\"]}".formatted(bruno)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(json(deliveryBoard(sakura), "$.orders[?(@.id == '" + bruno + "')].status")).contains("READY");
    }
}
