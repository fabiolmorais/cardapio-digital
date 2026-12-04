package br.com.cardapio.adapter.in.web.delivery;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O painel Delivery (ADR 0016, etapa D1.3): aceitar com o tempo de preparo (o pedido vai para a
 * cozinha), o "pronto" que vem da cozinha, a retirada que fecha a comanda, a recusa com o motivo, o
 * aceite automático e a pausa dos pedidos novos.
 */
@IntegrationTest
class DeliveryBoardFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final String PHONE = "(11) 98765-4321";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String owner, UUID establishmentId, String slug) {
    }

    record Placed(String token, UUID id) {
    }

    private Restaurant sakura;
    private UUID guioza;
    private UUID uramaki;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
        UUID category = UUID.fromString(json(send("POST", sakura.owner(), "/api/v1/menu-categories",
                "{\"name\":\"Japonês\"}"), "$.id"));
        guioza = product(sakura, category, "Guioza", 2990);
        uramaki = product(sakura, category, "Uramaki Filadélfia", 3690);
        openDelivery(sakura, false);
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

    private UUID product(Restaurant r, UUID category, String name, long price) throws Exception {
        MvcTestResult created = send("POST", r.owner(), "/api/v1/products", """
                {"categoryId":"%s","name":"%s","priceCents":%d,"featured":false,"available":true}
                """.formatted(category, name, price));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return UUID.fromString(json(created, "$.id"));
    }

    /** Liga o delivery aberto agora: de uma hora atrás até daqui a duas, no relógio de São Paulo. */
    private void openDelivery(Restaurant r, boolean autoAccept) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        assertThat(send("PUT", r.owner(), "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX","CASH"],
                 "autoAccept":%s,"payOnPickupKnownOnly":false,
                 "hours":[{"day":"%s","opens":"%s","closes":"%s"}]}
                """.formatted(autoAccept, opens.getDayOfWeek(), opens.format(HH_MM), now.plusHours(2).format(HH_MM))))
                .hasStatusOk();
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

    private static <T> T read(MvcTestResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private static String base(Restaurant r) {
        return "/api/v1/public/delivery/" + r.slug();
    }

    private String lastCode(String phone) throws Exception {
        MvcTestResult outbox = send("GET", null, "/api/v1/dev/outbox?phone=" + phone.replaceAll("\\D", ""), null);
        assertThat(outbox).hasStatusOk();
        Matcher digits = Pattern.compile("para pedir é (\\d{6})").matcher(json(outbox, "$[0].text"));
        assertThat(digits.find()).isTrue();
        return digits.group(1);
    }

    /** O João confirma o celular e pede 2 guiozas e 1 uramaki para retirar, pagando em dinheiro. */
    private Placed place(Restaurant r) throws Exception {
        assertThat(send("POST", null, base(r) + "/phone-codes",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(PHONE))).hasStatus(HttpStatus.ACCEPTED);
        MvcTestResult confirmed = send("POST", null, base(r) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(PHONE, lastCode(PHONE)));
        Cookie cookie = confirmed.getResponse().getCookie(DeliveryCustomerCookie.NAME);
        MvcTestResult placed = send("POST", null, base(r) + "/orders", """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":2},
                 {"productId":"%s","quantity":1,"note":"sem cebolinha"}],
                 "payment":"CASH","changeForCents":20000}
                """.formatted(guioza, uramaki), cookie);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");
        UUID id = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class, token);
        return new Placed(token, id);
    }

    private MvcTestResult board(Restaurant r) {
        MvcTestResult board = send("GET", r.owner(), "/api/v1/delivery-orders", null);
        assertThat(board).hasStatusOk();
        return board;
    }

    private MvcTestResult page(Placed placed) {
        return send("GET", null, "/api/v1/public/delivery-orders/" + placed.token(), null);
    }

    private MvcTestResult kitchen(Restaurant r) {
        return send("GET", r.owner(), "/api/v1/order-items", null);
    }

    private Map<String, Object> tab(Placed placed) {
        return jdbc.queryForMap("""
                SELECT t.status, t.total_cents, t.payment_method FROM tab t
                  JOIN delivery_order d ON d.tab_id = t.id WHERE d.id = ?
                """, placed.id());
    }

    @Test
    void acceptedOrderGoesToTheKitchenGetsReadyAndThePickupClosesTheTab() throws Exception {
        Placed placed = place(sakura);

        // Novo: no painel, com o cliente; ainda fora da cozinha.
        MvcTestResult board = board(sakura);
        assertThat(json(board, "$.orders[0].status")).isEqualTo("RECEIVED");
        assertThat(json(board, "$.orders[0].customerName")).isEqualTo("João");
        assertThat(json(board, "$.orders[0].customerPhone")).isEqualTo("11987654321");
        assertThat(json(board, "$.orders[0].finishedOrders")).isEqualTo("0");
        assertThat(json(board, "$.orders[0].totalCents")).isEqualTo("9670");
        assertThat(DeliveryBoardFlowTest.<List<Object>>read(board, "$.orders[0].items[*].name")).isEqualTo(List.of("Guioza", "Uramaki Filadélfia"));
        assertThat(json(board, "$.placedToday")).isEqualTo("1");
        assertThat(json(board, "$.enabled")).isEqualTo("true");
        assertThat(json(board, "$.open")).isEqualTo("true");
        assertThat(json(board, "$.prepMinutes")).isEqualTo("25");
        assertThat(json(kitchen(sakura), "$.totalElements")).isEqualTo("0");
        // A confirmação do garçom não serve para o pedido do delivery, nem lista ele.
        assertThat(json(send("GET", sakura.owner(), "/api/v1/orders/awaiting-approval", null), "$.totalElements"))
                .isEqualTo("0");
        UUID orderId = jdbc.queryForObject("SELECT order_id FROM delivery_order WHERE id = ?", UUID.class,
                placed.id());
        assertThat(send("POST", sakura.owner(), "/api/v1/orders/" + orderId + "/approve", null))
                .hasStatus(HttpStatus.CONFLICT);

        // Fora da faixa de tempo: 400, e o pedido continua novo.
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/accept",
                "{\"prepMinutes\":2}")).hasStatus(HttpStatus.BAD_REQUEST);
        // Ainda não está pronto: não dá para entregar.
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/pickup", null))
                .hasStatus(HttpStatus.CONFLICT);

        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.CONFLICT);
        board = board(sakura);
        assertThat(json(board, "$.orders[0].status")).isEqualTo("ACCEPTED");
        assertThat(json(board, "$.orders[0].prepMinutes")).isEqualTo("20");
        assertThat(json(page(placed), "$.status")).isEqualTo("ACCEPTED");
        assertThat(json(page(placed), "$.readyBy")).isNotEqualTo("null");

        // A cozinha recebe, com o nome do cliente para chamar.
        MvcTestResult queue = kitchen(sakura);
        assertThat(json(queue, "$.totalElements")).isEqualTo("2");
        assertThat(json(queue, "$.content[0].tableLabel")).isEqualTo("Retirada");
        assertThat(json(queue, "$.content[0].counterName")).isEqualTo("João");
        // A ficha diz "Retirada", não "Balcão": o canal vai junto, na fila e na comanda impressa.
        assertThat(json(queue, "$.content[0].channel")).isEqualTo("PICKUP");
        MvcTestResult print = send("GET", sakura.owner(), "/api/v1/print-jobs?kind=ORDER", null);
        assertThat(json(print, "$.content[0].counterName")).isEqualTo("João");
        assertThat(json(print, "$.content[0].channel")).isEqualTo("PICKUP");
        List<String> items = read(queue, "$.content[*].id");

        // O primeiro pronto não basta; com o último, o pedido fica pronto sozinho.
        assertThat(send("POST", sakura.owner(), "/api/v1/order-items/" + items.get(0) + "/ready", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(json(board(sakura), "$.orders[0].status")).isEqualTo("ACCEPTED");
        assertThat(send("POST", sakura.owner(), "/api/v1/order-items/" + items.get(1) + "/ready", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        board = board(sakura);
        assertThat(json(board, "$.orders[0].status")).isEqualTo("READY");
        assertThat(json(board, "$.orders[0].readyAt")).isNotEqualTo("null");
        assertThat(json(page(placed), "$.status")).isEqualTo("READY");

        // "Recebi e entreguei ao cliente": a comanda fecha com o dinheiro e o total do pedido.
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/pickup", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(DeliveryBoardFlowTest.<List<Object>>read(board(sakura), "$.orders")).isEqualTo(List.of());
        assertThat(json(page(placed), "$.status")).isEqualTo("PICKED_UP");
        assertThat(tab(placed)).containsEntry("status", "CLOSED").containsEntry("total_cents", 9670L)
                .containsEntry("payment_method", "CASH");
        assertThat(json(kitchen(sakura), "$.totalElements")).isEqualTo("0");

        // O próximo pedido do João mostra que ele já buscou um.
        place(sakura);
        assertThat(json(board(sakura), "$.orders[0].finishedOrders")).isEqualTo("1");
    }

    @Test
    void theRefusalTellsTheCustomerWhyAndClosesTheTabWithNothingToPay() throws Exception {
        Placed placed = place(sakura);

        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/refuse",
                "{\"reason\":\"  \"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/refuse",
                "{\"reason\":\"Acabou o salmão por hoje.\"}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + placed.id() + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.CONFLICT);

        MvcTestResult page = page(placed);
        assertThat(json(page, "$.status")).isEqualTo("REFUSED");
        assertThat(json(page, "$.refusalReason")).isEqualTo("Acabou o salmão por hoje.");
        assertThat(DeliveryBoardFlowTest.<List<Object>>read(page, "$.items[*].canceled")).isEqualTo(List.of(true, true));
        assertThat(json(page, "$.totalCents")).isEqualTo("0");
        assertThat(DeliveryBoardFlowTest.<List<Object>>read(board(sakura), "$.orders")).isEqualTo(List.of());
        assertThat(json(kitchen(sakura), "$.totalElements")).isEqualTo("0");
        assertThat(tab(placed)).containsEntry("status", "CLOSED").containsEntry("total_cents", 0L);
    }

    @Test
    void withTheAutoAcceptTheOrderGoesStraightToTheKitchen() throws Exception {
        openDelivery(sakura, true);
        Placed placed = place(sakura);

        MvcTestResult board = board(sakura);
        assertThat(json(board, "$.orders[0].status")).isEqualTo("ACCEPTED");
        assertThat(json(board, "$.orders[0].prepMinutes")).isEqualTo("25");
        assertThat(json(page(placed), "$.status")).isEqualTo("ACCEPTED");
        assertThat(json(kitchen(sakura), "$.totalElements")).isEqualTo("2");
    }

    @Test
    void thePauseStopsNewOrdersUntilTheTeamResumes() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/paused", "{\"paused\":true}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(json(board(sakura), "$.paused")).isEqualTo("true");
        assertThat(json(board(sakura), "$.open")).isEqualTo("false");
        assertThat(json(send("GET", null, base(sakura), null), "$.open")).isEqualTo("false");

        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/paused", "{\"paused\":false}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(json(board(sakura), "$.open")).isEqualTo("true");
        place(sakura);
    }

    @Test
    void anotherRestaurantSeesNothingAndGets404() throws Exception {
        Placed placed = place(sakura);
        Restaurant tanuki = newRestaurant("Tanuki Lámen");

        assertThat(DeliveryBoardFlowTest.<List<Object>>read(board(tanuki), "$.orders")).isEqualTo(List.of());
        assertThat(json(board(tanuki), "$.enabled")).isEqualTo("false");
        assertThat(send("POST", tanuki.owner(), "/api/v1/delivery-orders/" + placed.id() + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("POST", tanuki.owner(), "/api/v1/delivery-orders/" + placed.id() + "/refuse",
                "{\"reason\":\"Trote\"}")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("POST", tanuki.owner(), "/api/v1/delivery-orders/" + placed.id() + "/pickup", null))
                .hasStatus(HttpStatus.NOT_FOUND);
        // Sem o delivery ligado, não há o que pausar.
        assertThat(send("PUT", tanuki.owner(), "/api/v1/delivery-settings/paused", "{\"paused\":true}"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        assertThat(json(board(sakura), "$.orders[0].status")).isEqualTo("RECEIVED");
        assertThat(send("GET", null, "/api/v1/delivery-orders", null)).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
