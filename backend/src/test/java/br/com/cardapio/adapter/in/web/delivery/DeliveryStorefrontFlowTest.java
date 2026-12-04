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
 * O link do delivery (ADR 0016, etapa D1.2): o cardápio pelo slug, o celular confirmado por código e o
 * pedido de retirada, que vira uma comanda com um pedido parado até o restaurante aceitar (D1.3).
 */
@IntegrationTest
class DeliveryStorefrontFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final String PHONE = "(11) 98765-4321";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String owner, UUID establishmentId, String slug) {
    }

    private Restaurant sakura;
    private UUID guioza;
    private UUID uramaki;
    private UUID ceviche;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
        UUID category = UUID.fromString(json(send("POST", sakura.owner(), "/api/v1/menu-categories",
                "{\"name\":\"Japonês\"}"), "$.id"));
        guioza = product(sakura, category, "Guioza", 2990, true, true);
        uramaki = product(sakura, category, "Uramaki Filadélfia", 3690, true, true);
        ceviche = product(sakura, category, "Ceviche", 4200, true, false);
        product(sakura, category, "Sashimi do rodízio", 0, false, true);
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

    private UUID product(Restaurant r, UUID category, String name, long price, boolean aLaCarte, boolean delivery)
            throws Exception {
        MvcTestResult created = send("POST", r.owner(), "/api/v1/products", """
                {"categoryId":"%s","name":"%s","priceCents":%d,"featured":false,"available":true,
                 "aLaCarte":%s,"availableForDelivery":%s}
                """.formatted(category, name, price, aLaCarte, delivery));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return UUID.fromString(json(created, "$.id"));
    }

    /** Liga o delivery aberto agora: de uma hora atrás até daqui a duas, no relógio de São Paulo. */
    private void openDelivery(Restaurant r, boolean knownOnly) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        settings(r, """
                [{"day":"%s","opens":"%s","closes":"%s"}]""".formatted(opens.getDayOfWeek(), opens.format(HH_MM),
                now.plusHours(2).format(HH_MM)), knownOnly);
    }

    private void settings(Restaurant r, String hours, boolean knownOnly) {
        assertThat(send("PUT", r.owner(), "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX","CASH"],
                 "autoAccept":false,"payOnPickupKnownOnly":%s,"hours":%s}
                """.formatted(knownOnly, hours))).hasStatusOk();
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

    /** O último código que a caixa de saída local mandou para o celular. */
    private String lastCode(String phone) throws Exception {
        MvcTestResult outbox = send("GET", null, "/api/v1/dev/outbox?phone=" + phone.replaceAll("\\D", ""), null);
        assertThat(outbox).hasStatusOk();
        Matcher digits = Pattern.compile("\\b(\\d{6})\\b").matcher(json(outbox, "$[0].text"));
        assertThat(digits.find()).isTrue();
        return digits.group(1);
    }

    /** Pede o código, confirma, e devolve o cookie do celular identificado. */
    private Cookie identify(Restaurant r, String phone, String name) throws Exception {
        assertThat(send("POST", null, base(r) + "/phone-codes",
                "{\"phone\":\"%s\",\"name\":\"%s\"}".formatted(phone, name))).hasStatus(HttpStatus.ACCEPTED);
        MvcTestResult confirmed = send("POST", null, base(r) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(phone, lastCode(phone)));
        assertThat(confirmed).hasStatusOk();
        Cookie cookie = confirmed.getResponse().getCookie(DeliveryCustomerCookie.NAME);
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private String order(UUID product, int quantity, String payment, String extra) {
        return """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":%d,"note":"sem cebolinha"}],"payment":"%s"%s}
                """.formatted(product, quantity, payment, extra);
    }

    @Test
    void theLinkShowsTheMenuOnlyWithTheDeliveryOn() throws Exception {
        assertThat(send("GET", null, base(sakura), null)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("GET", null, "/api/v1/public/delivery/nao-existe", null)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("GET", null, "/api/v1/public/delivery/Slug_Errado", null)).hasStatus(HttpStatus.NOT_FOUND);

        openDelivery(sakura, false);
        MvcTestResult link = send("GET", null, base(sakura), null);
        assertThat(link).hasStatusOk();
        assertThat(json(link, "$.establishmentName")).isEqualTo("Sakura Sushi");
        assertThat(json(link, "$.open")).isEqualTo("true");
        assertThat(json(link, "$.pickupAddress")).isEqualTo("Rua das Flores, 120");
        assertThat(JsonPath.<List<String>>read(link.getResponse().getContentAsString(), "$.payOnPickup"))
                .containsExactly("PIX", "CASH");
        // O que é só do rodízio não entra; o que não vai no delivery aparece como "Só no salão".
        assertThat(JsonPath.<List<String>>read(link.getResponse().getContentAsString(),
                "$.menu.categories[0].products[*].name")).containsExactly("Guioza", "Uramaki Filadélfia", "Ceviche");
        assertThat(JsonPath.<List<String>>read(link.getResponse().getContentAsString(), "$.onlyInHouse"))
                .containsExactly(ceviche.toString());

        // Sem horário agora, o link abre, mas fechado.
        settings(sakura, "[]", false);
        assertThat(json(send("GET", null, base(sakura), null), "$.open")).isEqualTo("false");
    }

    @Test
    void theCustomerConfirmsThePhoneByCodeAndPlacesAPickupOrder() throws Exception {
        openDelivery(sakura, false);
        assertThat(json(send("GET", null, base(sakura) + "/customer", null), "$.identified")).isEqualTo("false");

        // Um código errado não identifica.
        assertThat(send("POST", null, base(sakura) + "/phone-codes",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(PHONE))).hasStatus(HttpStatus.ACCEPTED);
        String code = lastCode(PHONE);
        String wrong = code.equals("000000") ? "111111" : "000000";
        assertThat(send("POST", null, base(sakura) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(PHONE, wrong)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        MvcTestResult confirmed = send("POST", null, base(sakura) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(PHONE, code));
        assertThat(confirmed).hasStatusOk();
        assertThat(json(confirmed, "$.name")).isEqualTo("João");
        assertThat(json(confirmed, "$.maskedPhone")).isEqualTo("(11) •••••-4321");
        Cookie cookie = confirmed.getResponse().getCookie(DeliveryCustomerCookie.NAME);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo(base(sakura));
        // O código já usado não vale de novo.
        assertThat(send("POST", null, base(sakura) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(PHONE, code)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        MvcTestResult me = send("GET", null, base(sakura) + "/customer", null, cookie);
        assertThat(json(me, "$.identified")).isEqualTo("true");
        assertThat(json(me, "$.name")).isEqualTo("João");

        MvcTestResult placed = send("POST", null, base(sakura) + "/orders",
                order(uramaki, 2, "CASH", ",\"changeForCents\":10000"), cookie);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");

        // A página do pedido: recebido, com os itens e o total, sem o nome nem o telefone do cliente.
        MvcTestResult page = send("GET", null, "/api/v1/public/delivery-orders/" + token, null);
        assertThat(page).hasStatusOk();
        assertThat(json(page, "$.status")).isEqualTo("RECEIVED");
        assertThat(json(page, "$.kind")).isEqualTo("PICKUP");
        assertThat(json(page, "$.number")).isEqualTo(json(placed, "$.number"));
        assertThat(json(page, "$.totalCents")).isEqualTo("7380");
        assertThat(json(page, "$.changeForCents")).isEqualTo("10000");
        assertThat(json(page, "$.items[0].name")).isEqualTo("Uramaki Filadélfia");
        assertThat(json(page, "$.items[0].note")).isEqualTo("sem cebolinha");
        assertThat(json(page, "$.pickupAddress")).isEqualTo("Rua das Flores, 120");
        assertThat(page.getResponse().getContentAsString()).doesNotContain("João").doesNotContain("4321");
        assertThat(send("GET", null, "/api/v1/public/delivery-orders/token-que-nao-existe", null))
                .hasStatus(HttpStatus.NOT_FOUND);

        // Uma comanda com um pedido, na Retirada, com o nome do cliente; o pedido espera o aceite.
        Map<String, Object> tab = jdbc.queryForMap("""
                SELECT t.channel, t.customer_name, d.kind, o.status, o.customer_id IS NOT NULL AS by_customer
                  FROM delivery_order x JOIN tab t ON t.id = x.tab_id JOIN dining_table d ON d.id = t.table_id
                  JOIN customer_order o ON o.id = x.order_id
                 WHERE x.public_token = ?
                """, token);
        assertThat(tab).containsEntry("channel", "PICKUP").containsEntry("customer_name", "João")
                .containsEntry("kind", "PICKUP").containsEntry("status", "PENDING_APPROVAL")
                .containsEntry("by_customer", true);
        // Fora da fila do garçom e das comandas do salão: o delivery tem o painel dele (D1.3).
        assertThat(json(send("GET", sakura.owner(), "/api/v1/orders/awaiting-approval", null), "$.totalElements"))
                .isEqualTo("0");
        assertThat(json(send("GET", sakura.owner(), "/api/v1/tabs/open", null), "$.totalElements")).isEqualTo("0");
    }

    @Test
    void theOrderNeedsAConfirmedPhoneAnOpenStoreAndTheRules() throws Exception {
        openDelivery(sakura, false);
        String body = order(guioza, 1, "PIX", "");
        assertThat(send("POST", null, base(sakura) + "/orders", body)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        Cookie cookie = identify(sakura, PHONE, "João");
        assertThat(send("POST", null, base(sakura) + "/orders", order(guioza, 1, "CARD", ""), cookie))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(send("POST", null, base(sakura) + "/orders",
                order(guioza, 1, "PIX", ",\"changeForCents\":5000"), cookie)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(send("POST", null, base(sakura) + "/orders", order(ceviche, 1, "PIX", ""), cookie))
                .hasStatus(HttpStatus.CONFLICT);

        // "Pagar na retirada só quem já pediu": o cliente novo não envia.
        openDelivery(sakura, true);
        assertThat(send("POST", null, base(sakura) + "/orders", body, cookie))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        // Fechado agora: não envia.
        settings(sakura, "[]", false);
        assertThat(send("POST", null, base(sakura) + "/orders", body, cookie))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delivery_order WHERE establishment_id = ?",
                Integer.class, sakura.establishmentId())).isZero();
    }

    @Test
    void theCookieOfOneRestaurantIsWorthNothingInAnother() throws Exception {
        openDelivery(sakura, false);
        Restaurant tokyo = newRestaurant("Tokyo Lamen");
        UUID category = UUID.fromString(json(send("POST", tokyo.owner(), "/api/v1/menu-categories",
                "{\"name\":\"Lámen\"}"), "$.id"));
        UUID lamen = product(tokyo, category, "Lámen", 4500, true, true);
        openDelivery(tokyo, false);

        Cookie atSakura = identify(sakura, PHONE, "João");
        Cookie sent = new Cookie(DeliveryCustomerCookie.NAME, atSakura.getValue());
        assertThat(json(send("GET", null, base(tokyo) + "/customer", null, sent), "$.identified")).isEqualTo("false");
        assertThat(send("POST", null, base(tokyo) + "/orders", order(lamen, 1, "PIX", ""), sent))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        // Nem o produto de um restaurante entra no pedido do outro.
        Cookie atTokyo = identify(tokyo, PHONE, "João");
        assertThat(send("POST", null, base(tokyo) + "/orders", order(guioza, 1, "PIX", ""), atTokyo))
                .hasStatus(HttpStatus.CONFLICT);

        // O mesmo telefone nos dois restaurantes são dois clientes.
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT establishment_id) FROM customer WHERE phone = ?",
                Integer.class, "11987654321")).isGreaterThanOrEqualTo(2);
    }

    @Test
    void notYouForgetsThisPhoneAndCodesAreLimited() throws Exception {
        openDelivery(sakura, false);
        String phone = "(21) 99876-5432";
        Cookie cookie = identify(sakura, phone, "Ana");

        MvcTestResult forgot = send("DELETE", null, base(sakura) + "/customer", null, cookie);
        assertThat(forgot).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(forgot.getResponse().getCookie(DeliveryCustomerCookie.NAME).getMaxAge()).isZero();
        assertThat(json(send("GET", null, base(sakura) + "/customer", null, cookie), "$.identified"))
                .isEqualTo("false");

        // Já foi um código; mais dois passam, e o quarto em meia hora é recusado.
        String request = "{\"phone\":\"%s\",\"name\":\"Ana\"}".formatted(phone);
        assertThat(send("POST", null, base(sakura) + "/phone-codes", request)).hasStatus(HttpStatus.ACCEPTED);
        assertThat(send("POST", null, base(sakura) + "/phone-codes", request)).hasStatus(HttpStatus.ACCEPTED);
        assertThat(send("POST", null, base(sakura) + "/phone-codes", request))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }
}
