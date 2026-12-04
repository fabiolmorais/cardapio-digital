package br.com.cardapio.adapter.in.web.billing;

import br.com.cardapio.domain.billing.model.DeliveryCharge;
import br.com.cardapio.domain.billing.model.DeliveryTariff;
import br.com.cardapio.domain.shared.model.Money;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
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
 * A cobrança do delivery (ADR 0017, D2.4): a estimativa na tela Assinatura, o dia do fechamento, o
 * script que fecha as faturas, o link parado com a fatura vencida e o script que marca o pagamento.
 */
@IntegrationTest
class DeliveryBillingFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String BILLING = "/api/v1/subscription/delivery";
    /** O cookie do celular confirmado do cliente do delivery. */
    private static final String CUSTOMER_COOKIE = "delivery_customer";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String owner, UUID establishmentId, String name, String slug, UUID guioza) {
    }

    private Restaurant sakura;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura " + UUID.randomUUID());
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
        // Ligado e aberto agora (de uma hora atrás até daqui a duas), só com a retirada.
        LocalDateTime now = LocalDateTime.now(SP).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        assertThat(send("PUT", owner, "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX"],
                 "autoAccept":false,"payOnPickupKnownOnly":false,
                 "hours":[{"day":"%s","opens":"%s","closes":"%s"}]}
                """.formatted(opens.getDayOfWeek(), opens.format(HH_MM), now.plusHours(2).format(HH_MM))))
                .hasStatusOk();
        return new Restaurant(owner, id, name, slug, UUID.fromString(json(guioza, "$.id")));
    }

    private MvcTestResult send(String method, String token, String uri, String body, Cookie... cookies) {
        var request = switch (method) {
            case "PUT" -> mvc.put().uri(uri);
            case "POST" -> mvc.post().uri(uri);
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

    /** Um cliente pede a retirada e a equipe aceita; devolve o id do pedido de delivery. */
    private UUID acceptedOrder(Restaurant r) throws Exception {
        String phone = "119" + ThreadLocalRandom.current().nextInt(6, 10)
                + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
        send("POST", null, base(r) + "/phone-codes", "{\"phone\":\"%s\",\"name\":\"Ana\"}".formatted(phone));
        Matcher digits = Pattern.compile("\\b(\\d{6})\\b")
                .matcher(json(send("GET", null, "/api/v1/dev/outbox?phone=" + phone, null), "$[0].text"));
        assertThat(digits.find()).isTrue();
        Cookie customer = send("POST", null, base(r) + "/phone-codes/confirm",
                "{\"phone\":\"%s\",\"code\":\"%s\"}".formatted(phone, digits.group(1)))
                .getResponse().getCookie(CUSTOMER_COOKIE);
        MvcTestResult placed = send("POST", null, base(r) + "/orders", """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":1}],"payment":"PIX"}
                """.formatted(r.guioza()), customer);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        UUID id = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class,
                json(placed, "$.token"));
        assertThat(send("POST", r.owner(), "/api/v1/delivery-orders/" + id + "/accept", "{\"prepMinutes\":20}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        return id;
    }

    /** O teste grátis acabou em tal hora, e a assinatura está paga (a mesa e o link funcionam). */
    private void endTrial(Restaurant r, String at) {
        jdbc.update("""
                UPDATE subscription s SET trial_ends_at = ?::timestamptz, status = 'ACTIVE', billing_cycle = 'MONTHLY',
                       current_period_end = now() + INTERVAL '30 days'
                  FROM establishment e WHERE e.organization_id = s.organization_id AND e.id = ?
                """, at, r.establishmentId());
    }

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(SP).toInstant();
    }

    private List<Map<String, Object>> closeInvoices(Restaurant r) throws Exception {
        String script = Files.readString(Path.of("../docs/operacao/cobrar-delivery.sql"));
        return jdbc.queryForList(script).stream().filter(row -> r.name().equals(row.get("restaurante"))).toList();
    }

    @Test
    void theOwnerSeesTheEstimateOfTheOpenPeriod() throws Exception {
        MvcTestResult trial = send("GET", sakura.owner(), BILLING, null);
        assertThat(trial).hasStatusOk();
        assertThat(json(trial, "$.billingDay")).isEqualTo("1");
        assertThat(json(trial, "$.pricePerOrderCents")).isEqualTo("49");
        assertThat(json(trial, "$.minimumCents")).isEqualTo("2990");
        // No teste grátis, os pedidos não contam.
        UUID duringTrial = acceptedOrder(sakura);
        assertThat(json(send("GET", sakura.owner(), BILLING, null), "$.estimate.orders")).isEqualTo("0");
        jdbc.update("UPDATE delivery_order SET accepted_at = now() - INTERVAL '2 hours' WHERE id = ?", duringTrial);

        // Acabou o teste: dois pedidos aceitos, R$ 0,98; o mínimo do pedaço de período é proporcional.
        endTrial(sakura, Instant.now().minus(1, ChronoUnit.HOURS).toString());
        jdbc.update("UPDATE delivery_switch SET switched_at = switched_at - INTERVAL '1 day' WHERE establishment_id = ?",
                sakura.establishmentId());
        acceptedOrder(sakura);
        acceptedOrder(sakura);
        MvcTestResult billing = send("GET", sakura.owner(), BILLING, null);
        assertThat(json(billing, "$.trial")).isEqualTo("false");
        assertThat(json(billing, "$.estimate.orders")).isEqualTo("2");
        assertThat(json(billing, "$.estimate.ordersCents")).isEqualTo("98");
        assertThat(Long.parseLong(json(billing, "$.estimate.minimumCents"))).isBetween(1L, 2990L);
        assertThat(json(billing, "$.overdue")).isEqualTo("false");
    }

    @Test
    void theOwnerChoosesTheClosingDayForTheNextClosing() throws Exception {
        MvcTestResult changed = send("PUT", sakura.owner(), BILLING + "/billing-day", "{\"day\":10}");
        assertThat(changed).hasStatusOk();
        assertThat(json(changed, "$.billingDay")).isEqualTo("1");
        assertThat(json(changed, "$.nextBillingDay")).isEqualTo("10");
        assertThat(send("PUT", sakura.owner(), BILLING + "/billing-day", "{\"day\":29}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theScriptClosesThePeriodsAndAnOverdueInvoiceStopsTheLink() throws Exception {
        endTrial(sakura, "2026-01-01T00:00:00-03:00");
        jdbc.update("DELETE FROM delivery_switch WHERE establishment_id = ?", sakura.establishmentId());
        jdbc.update("INSERT INTO delivery_switch (id, establishment_id, enabled, switched_at) VALUES (?, ?, TRUE, ?)",
                UUID.randomUUID(), sakura.establishmentId(), java.sql.Timestamp.from(at("2026-09-15T10:00")));
        jdbc.update("UPDATE delivery_billing SET period_start = ?, next_billing_day = 10 WHERE establishment_id = ?",
                java.sql.Timestamp.from(at("2026-09-15T10:00")), sakura.establishmentId());
        for (int i = 0; i < 2; i++) {
            jdbc.update("UPDATE delivery_order SET accepted_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(at("2026-10-10T12:00")), acceptedOrder(sakura));
        }

        // O primeiro período, de 15/09 às 10h até 01/10, só com o mínimo proporcional: a mesma conta da tela.
        List<Map<String, Object>> first = closeInvoices(sakura);
        assertThat(first).hasSize(1);
        Money proportional = DeliveryCharge.of(at("2026-09-15T10:00"), at("2026-10-01T00:00"),
                at("2026-01-01T00:00"), Map.of(), true, false, List.of(new DeliveryTariff(LocalDate.parse("2026-01-01"),
                        Money.ofCents(49), Money.ofCents(2990), Money.ofCents(11990))), SP).amount();
        assertThat(jdbc.queryForObject("""
                SELECT amount_cents FROM delivery_invoice WHERE establishment_id = ? ORDER BY period_start LIMIT 1
                """, Long.class, sakura.establishmentId())).isEqualTo(proportional.cents()).isEqualTo(1553L);
        // Fechou em 01/10 (quinta): vence no 5º dia útil, 08/10. O dia 10 escolhido vale daqui para a frente.
        assertThat(first.getFirst().get("vencimento")).isEqualTo(Date.valueOf("2026-10-08"));
        assertThat(jdbc.queryForObject("SELECT billing_day FROM delivery_billing WHERE establishment_id = ?",
                Integer.class, sakura.establishmentId())).isEqualTo(10);

        // De 01/10 até 10/10 (o período da troca): os 2 pedidos aceitos ficam abaixo do mínimo proporcional.
        List<Map<String, Object>> second = closeInvoices(sakura);
        assertThat(second.getFirst().get("pedidos")).isEqualTo(0);
        // Os pedidos foram aceitos em 10/10 ao meio-dia: entram no período seguinte, de 10/10 a 10/11.
        List<Map<String, Object>> third = closeInvoices(sakura);
        assertThat(third.getFirst().get("pedidos")).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT amount_cents FROM delivery_invoice WHERE establishment_id = ? ORDER BY period_start DESC LIMIT 1
                """, Long.class, sakura.establishmentId())).isEqualTo(2990L);
        // Fechou em 10/11 (terça); o 15/11 cai num domingo e o 20/11 numa sexta: 11, 12, 13, 16, 17.
        assertThat(third.getFirst().get("vencimento")).isEqualTo(Date.valueOf("2026-11-17"));

        // As faturas vencidas: o link para de aceitar pedidos, e o dono vê na tela.
        assertThat(json(send("GET", null, base(sakura), null), "$.open")).isEqualTo("false");
        assertThat(json(send("GET", sakura.owner(), BILLING, null), "$.overdue")).isEqualTo("true");
        MvcTestResult invoices = send("GET", sakura.owner(), BILLING + "/invoices", null);
        assertThat(json(invoices, "$.totalElements")).isEqualTo("3");
        assertThat(json(invoices, "$.content[0].status")).isEqualTo("OVERDUE");
        assertThat(json(invoices, "$.content[0].orders")).isEqualTo("2");

        // Outro restaurante não vê as faturas nem os pedidos deste, e o link dele segue aberto.
        Restaurant other = newRestaurant("Outro " + UUID.randomUUID());
        assertThat(json(send("GET", other.owner(), BILLING + "/invoices", null), "$.totalElements")).isEqualTo("0");
        assertThat(json(send("GET", other.owner(), BILLING, null), "$.overdue")).isEqualTo("false");
        assertThat(json(send("GET", null, base(other), null), "$.open")).isEqualTo("true");

        // Pago: o link volta na hora.
        String receive = Files.readString(Path.of("../docs/operacao/receber-fatura-delivery.sql"))
                .replace(":'slug'", "?");
        assertThat(jdbc.queryForList(receive, sakura.slug())).hasSize(3);
        assertThat(json(send("GET", null, base(sakura), null), "$.open")).isEqualTo("true");
        assertThat(json(send("GET", sakura.owner(), BILLING + "/invoices", null), "$.content[0].status"))
                .isEqualTo("PAID");
    }
}
