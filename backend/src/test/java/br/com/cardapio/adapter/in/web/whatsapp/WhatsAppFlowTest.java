package br.com.cardapio.adapter.in.web.whatsapp;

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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O WhatsApp do restaurante (ADR 0016, etapa D1.4): o aviso da Meta só com a assinatura, a resposta
 * automática com o link que já identifica o cliente, o silêncio de 12 horas (e depois de a equipe
 * responder), a confirmação do celular por mensagem, os avisos do pedido dentro da janela de 24 horas e
 * a tela da gestão. A Meta é simulada pela caixa de saída local.
 */
@IntegrationTest
class WhatsAppFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    /** O cookie do cliente do delivery (DeliveryCustomerCookie). */
    private static final String CUSTOMER_COOKIE = "delivery_customer";
    private static final String APP_SECRET = "segredo-do-app-so-para-testes";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final Pattern LINK = Pattern.compile("/d/([a-z0-9-]+)\\?c=([A-Za-z0-9_-]+)");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String owner, UUID establishmentId, String slug, String phoneNumberId) {
    }

    private Restaurant sakura;
    private UUID guioza;
    /** Um celular por teste: a caixa de saída é a mesma em todos. */
    private String phone;

    @BeforeEach
    void sakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
        UUID category = UUID.fromString(json(send("POST", sakura.owner(), "/api/v1/menu-categories",
                "{\"name\":\"Japonês\"}"), "$.id"));
        MvcTestResult product = send("POST", sakura.owner(), "/api/v1/products", """
                {"categoryId":"%s","name":"Guioza","priceCents":2990,"featured":false,"available":true}
                """.formatted(category));
        guioza = UUID.fromString(json(product, "$.id"));
        openDelivery(sakura);
        connect(sakura);
        // Celular de verdade: depois do 9, começa de 6 a 9 (é o que diz que falta o nono dígito no WhatsApp).
        phone = "119" + ThreadLocalRandom.current().nextInt(6, 10)
                + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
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
        String phoneNumberId = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L));
        return new Restaurant(json(login, "$.accessToken"), id, slug, phoneNumberId);
    }

    private void openDelivery(Restaurant r) {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime opens = now.minusHours(1);
        assertThat(send("PUT", r.owner(), "/api/v1/delivery-settings", """
                {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX","CASH"],
                 "autoAccept":false,"payOnPickupKnownOnly":false,
                 "hours":[{"day":"%s","opens":"%s","closes":"%s"}]}
                """.formatted(opens.getDayOfWeek(), opens.format(HH_MM), now.plusHours(2).format(HH_MM))))
                .hasStatusOk();
    }

    private void connect(Restaurant r) {
        assertThat(send("PUT", r.owner(), "/api/v1/dev/whatsapp/connection",
                "{\"phoneNumberId\":\"%s\",\"displayPhone\":\"(11) 3456-7890\"}".formatted(r.phoneNumberId())))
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

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(APP_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private MvcTestResult webhook(String body, String signature) {
        var request = mvc.post().uri(WhatsAppWebhookController.PATH).contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (signature != null) {
            request = request.header("X-Hub-Signature-256", signature);
        }
        return request.exchange();
    }

    private static String inbound(Restaurant r, String waId, String name, String text) {
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"1","changes":[{"field":"messages","value":{
                 "messaging_product":"whatsapp","metadata":{"display_phone_number":"551134567890","phone_number_id":"%s"},
                 "contacts":[{"profile":{"name":"%s"},"wa_id":"%s"}],
                 "messages":[{"from":"%s","id":"wamid.%s","timestamp":"%d","type":"text","text":{"body":"%s"}}]}}]}]}
                """.formatted(r.phoneNumberId(), name, waId, waId, UUID.randomUUID(), Instant.now().getEpochSecond(),
                text);
    }

    /** O cliente escreve ao número do restaurante (a Meta avisa, assinado). */
    private void customerWrites(Restaurant r, String text) throws Exception {
        String body = inbound(r, "55" + phone, "João Silva", text);
        assertThat(webhook(body, sign(body))).hasStatusOk();
    }

    private List<String> outbox() throws Exception {
        MvcTestResult outbox = send("GET", null, "/api/v1/dev/outbox?phone=" + phone, null);
        assertThat(outbox).hasStatusOk();
        return JsonPath.read(outbox.getResponse().getContentAsString(), "$[*].text");
    }

    /** Os avisos saem depois do commit, noutra thread: espera até 5 s. */
    private List<String> outboxUntil(Predicate<List<String>> condition) throws Exception {
        List<String> sent = outbox();
        for (int i = 0; i < 50 && !condition.test(sent); i++) {
            Thread.sleep(100);
            sent = outbox();
        }
        return sent;
    }

    private static Matcher link(String text) {
        Matcher link = LINK.matcher(text);
        assertThat(link.find()).as("link no texto: %s", text).isTrue();
        return link;
    }

    private String base(Restaurant r) {
        return "/api/v1/public/delivery/" + r.slug();
    }

    @Test
    void theMetaChecksTheAddressWithTheVerifyToken() {
        String uri = WhatsAppWebhookController.PATH + "?hub.mode=subscribe&hub.challenge=1158201444&hub.verify_token=";
        MvcTestResult ok = send("GET", null, uri + "token-de-verificacao-so-para-testes", null);
        assertThat(ok).hasStatusOk().hasBodyTextEqualTo("1158201444");
        assertThat(send("GET", null, uri + "outro", null)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void onlySignedNoticesAreRead() throws Exception {
        String body = inbound(sakura, "55" + phone, "João", "Oi");
        assertThat(webhook(body, null)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(webhook(body, "sha256=" + "0".repeat(64))).hasStatus(HttpStatus.UNAUTHORIZED);
        // Assinado com o corpo de outra mensagem: também não.
        assertThat(webhook(body.replace("Oi", "Olá"), sign(body))).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(outbox()).isEmpty();
    }

    @Test
    void theFirstMessageGetsTheLinkThatIdentifiesTheCustomerOnce() throws Exception {
        // O WhatsApp manda o celular sem o nono dígito: volta com ele.
        String body = inbound(sakura, "5511" + phone.substring(3), "João Silva", "Quero ver o cardápio");
        assertThat(webhook(body, sign(body))).hasStatusOk();

        List<String> sent = outbox();
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst()).startsWith("Oi! Este é o cardápio do Sakura Sushi para pedir:\nhttp")
                .endsWith("Se preferir falar com a gente, é só escrever aqui.");
        Matcher link = link(sent.getFirst());
        assertThat(link.group(1)).isEqualTo(sakura.slug());

        // Noutro restaurante, o link não vale.
        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        openDelivery(tanuki);
        assertThat(send("POST", null, base(tanuki) + "/customer-links",
                "{\"token\":\"%s\"}".formatted(link.group(2)))).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);

        MvcTestResult claimed = send("POST", null, base(sakura) + "/customer-links",
                "{\"token\":\"%s\"}".formatted(link.group(2)));
        assertThat(claimed).hasStatusOk();
        assertThat(json(claimed, "$.name")).isEqualTo("João Silva");
        assertThat(json(claimed, "$.identified")).isEqualTo("true");
        Cookie cookie = claimed.getResponse().getCookie(CUSTOMER_COOKIE);
        assertThat(cookie).isNotNull();
        assertThat(json(send("GET", null, base(sakura) + "/customer", null, cookie), "$.identified")).isEqualTo("true");

        // Uma vez só.
        assertThat(send("POST", null, base(sakura) + "/customer-links",
                "{\"token\":\"%s\"}".formatted(link.group(2)))).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void theAutoReplyStaysQuietFor12HoursAndAfterTheStaffAnswers() throws Exception {
        customerWrites(sakura, "Oi");
        customerWrites(sakura, "Vocês abrem amanhã?");
        assertThat(outbox()).hasSize(1);

        // 13 horas depois, responde de novo.
        jdbc.update("""
                UPDATE whatsapp_conversation SET last_auto_reply_at = last_auto_reply_at - INTERVAL '13 hours'
                 WHERE establishment_id = ?""", sakura.establishmentId());
        customerWrites(sakura, "Oi de novo");
        assertThat(outbox()).hasSize(2);

        // A equipe respondeu pelo app: 12 horas sem resposta automática, mesmo com a anterior antiga.
        jdbc.update("""
                UPDATE whatsapp_conversation SET last_auto_reply_at = last_auto_reply_at - INTERVAL '13 hours'
                 WHERE establishment_id = ?""", sakura.establishmentId());
        String echo = """
                {"object":"whatsapp_business_account","entry":[{"id":"1","changes":[{"field":"smb_message_echoes",
                 "value":{"messaging_product":"whatsapp","metadata":{"phone_number_id":"%s"},
                 "message_echoes":[{"from":"551134567890","to":"55%s","id":"wamid.1","timestamp":"%d","type":"text",
                 "text":{"body":"Abrimos às 18h!"}}]}}]}]}
                """.formatted(sakura.phoneNumberId(), phone, Instant.now().getEpochSecond());
        assertThat(webhook(echo, sign(echo))).hasStatusOk();
        customerWrites(sakura, "Obrigado");
        assertThat(outbox()).hasSize(2);

        // Desligada na gestão: nada.
        jdbc.update("DELETE FROM whatsapp_conversation WHERE establishment_id = ?", sakura.establishmentId());
        assertThat(send("PUT", sakura.owner(), "/api/v1/whatsapp/auto-reply",
                "{\"autoReply\":false,\"replyText\":null}")).hasStatusOk();
        customerWrites(sakura, "Oi");
        assertThat(outbox()).hasSize(2);
    }

    @Test
    void noAutoReplyWithTheDeliveryOffOrForAnUnknownNumber() throws Exception {
        String other = inbound(new Restaurant(null, null, null, "999"), "55" + phone, "João", "Oi");
        assertThat(webhook(other, sign(other))).hasStatusOk();
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", """
                {"enabled":false,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX"],
                 "autoAccept":false,"payOnPickupKnownOnly":false,"hours":[]}
                """)).hasStatusOk();
        customerWrites(sakura, "Oi");
        assertThat(outbox()).isEmpty();
    }

    @Test
    void theCustomerConfirmsThePhoneBySendingTheMessageAndOrdersGetNotices() throws Exception {
        MvcTestResult started = send("POST", null, base(sakura) + "/whatsapp-confirmations",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(phone));
        assertThat(started).hasStatus(HttpStatus.CREATED);
        String message = json(started, "$.message");
        String pollToken = json(started, "$.pollToken");
        assertThat(message).matches("Confirmar meu pedido no Sakura Sushi · código \\d{4}");
        assertThat(json(started, "$.chatLink")).startsWith("https://wa.me/551134567890?text=Confirmar%20meu%20pedido");

        String poll = "{\"pollToken\":\"%s\"}".formatted(pollToken);
        MvcTestResult waiting = send("POST", null, base(sakura) + "/whatsapp-confirmations/poll", poll);
        assertThat(waiting).hasStatusOk();
        assertThat(json(waiting, "$.confirmed")).isEqualTo("false");

        // Um código errado não confirma (e recebe a resposta automática, como qualquer mensagem).
        customerWrites(sakura, "Confirmar meu pedido no Sakura Sushi · código " + (message.endsWith("0000") ? "1111"
                : "0000"));
        assertThat(json(send("POST", null, base(sakura) + "/whatsapp-confirmations/poll", poll), "$.confirmed"))
                .isEqualTo("false");

        customerWrites(sakura, message);
        MvcTestResult confirmed = send("POST", null, base(sakura) + "/whatsapp-confirmations/poll", poll);
        assertThat(confirmed).hasStatusOk();
        assertThat(json(confirmed, "$.confirmed")).isEqualTo("true");
        assertThat(json(confirmed, "$.customer.name")).isEqualTo("João");
        Cookie cookie = confirmed.getResponse().getCookie(CUSTOMER_COOKIE);
        assertThat(cookie).isNotNull();
        // A sessão sai uma vez só; noutro restaurante, o token nem existe.
        assertThat(send("POST", null, base(sakura) + "/whatsapp-confirmations/poll", poll))
                .hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);

        // Pede e acompanha pelo WhatsApp: aceito, pronto.
        MvcTestResult placed = send("POST", null, base(sakura) + "/orders", """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":1}],"payment":"PIX"}""".formatted(guioza), cookie);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");
        UUID orderId = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class, token);
        int before = outbox().size();
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + orderId + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NO_CONTENT);
        List<String> sent = outboxUntil(s -> s.size() > before);
        assertThat(sent.getFirst()).startsWith("Sakura Sushi: recebemos o seu pedido nº")
                .contains("Fica pronto por volta das").endsWith("/p/" + token);

        List<String> items = JsonPath.read(send("GET", sakura.owner(), "/api/v1/order-items", null).getResponse()
                .getContentAsString(), "$.content[*].id");
        for (String item : items) {
            assertThat(send("POST", sakura.owner(), "/api/v1/order-items/" + item + "/ready", null))
                    .hasStatus(HttpStatus.NO_CONTENT);
        }
        sent = outboxUntil(s -> s.size() > before + 1);
        assertThat(sent.getFirst()).startsWith("Sakura Sushi: o seu pedido nº").endsWith("está pronto. Pode vir buscar!");

        // Recusado: o motivo vai junto.
        MvcTestResult second = send("POST", null, base(sakura) + "/orders", """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":1}],"payment":"PIX"}""".formatted(guioza), cookie);
        UUID secondId = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class,
                json(second, "$.token"));
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + secondId + "/refuse",
                "{\"reason\":\"Acabou a massa.\"}")).hasStatus(HttpStatus.NO_CONTENT);
        sent = outboxUntil(s -> s.size() > before + 2);
        assertThat(sent.getFirst()).startsWith("Sakura Sushi: não conseguimos aceitar o seu pedido nº")
                .endsWith("Motivo: Acabou a massa.");
    }

    @Test
    void theDeliveryCustomerHearsWhenTheOrderLeavesAndArrives() throws Exception {
        customerWrites(sakura, "Oi");
        Cookie cookie = send("POST", null, base(sakura) + "/customer-links",
                "{\"token\":\"%s\"}".formatted(link(outbox().getFirst()).group(2))).getResponse()
                .getCookie(CUSTOMER_COOKIE);
        // A entrega ligada (D2.2), com o ponto de saída na Sé, e um endereço com o pino perto dele.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings/area", """
                {"delivers":true,"minimumOrderCents":0,"payOnDelivery":["PIX"],
                 "origin":{"latitude":-23.5505,"longitude":-46.6333},"bands":[{"upToMeters":5000,"feeCents":600}]}
                """)).hasStatusOk();
        MvcTestResult address = send("POST", null, base(sakura) + "/addresses", """
                {"address":{"postalCode":"01310100","street":"Avenida Paulista","number":"1000",
                 "neighborhood":"Bela Vista","city":"São Paulo","state":"SP"},
                 "pin":{"latitude":-23.5405,"longitude":-46.6333}}""", cookie);
        assertThat(address).hasStatus(HttpStatus.CREATED);
        MvcTestResult placed = send("POST", null, base(sakura) + "/orders", """
                {"kind":"DELIVERY","addressId":"%s","items":[{"productId":"%s","quantity":1}],"payment":"PIX"}
                """.formatted(json(address, "$.id"), guioza), cookie);
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        String token = json(placed, "$.token");
        UUID orderId = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class, token);
        int before = outbox().size();

        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + orderId + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NO_CONTENT);
        List<String> sent = outboxUntil(s -> s.size() > before);
        assertThat(sent.getFirst()).contains("para entregar. Sai para a entrega por volta das").endsWith("/p/" + token);

        // Pronto, na entrega, não avisa: o próximo aviso é a saída.
        List<String> items = JsonPath.read(send("GET", sakura.owner(), "/api/v1/order-items", null).getResponse()
                .getContentAsString(), "$.content[*].id");
        for (String item : items) {
            assertThat(send("POST", sakura.owner(), "/api/v1/order-items/" + item + "/ready", null))
                    .hasStatus(HttpStatus.NO_CONTENT);
        }
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + orderId + "/dispatch", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        sent = outboxUntil(s -> s.size() > before + 1);
        assertThat(sent.getFirst()).startsWith("Sakura Sushi: o seu pedido nº")
                .contains("saiu para a entrega").endsWith("/p/" + token);

        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + orderId + "/deliver", null))
                .hasStatus(HttpStatus.NO_CONTENT);
        sent = outboxUntil(s -> s.size() > before + 2);
        assertThat(sent.getFirst()).endsWith("entregue. Bom apetite!");
        assertThat(outbox()).hasSize(before + 3);
    }

    @Test
    void outsideThe24HourWindowNoNoticeGoes() throws Exception {
        customerWrites(sakura, "Oi");
        Cookie cookie = send("POST", null, base(sakura) + "/customer-links",
                "{\"token\":\"%s\"}".formatted(link(outbox().getFirst()).group(2))).getResponse()
                .getCookie(CUSTOMER_COOKIE);
        jdbc.update("""
                UPDATE whatsapp_conversation SET last_inbound_at = last_inbound_at - INTERVAL '25 hours'
                 WHERE establishment_id = ?""", sakura.establishmentId());
        MvcTestResult placed = send("POST", null, base(sakura) + "/orders", """
                {"kind":"PICKUP","items":[{"productId":"%s","quantity":1}],"payment":"PIX"}""".formatted(guioza), cookie);
        UUID orderId = jdbc.queryForObject("SELECT id FROM delivery_order WHERE public_token = ?", UUID.class,
                json(placed, "$.token"));
        assertThat(send("POST", sakura.owner(), "/api/v1/delivery-orders/" + orderId + "/accept",
                "{\"prepMinutes\":20}")).hasStatus(HttpStatus.NO_CONTENT);
        Thread.sleep(500);
        assertThat(outbox()).hasSize(1);
    }

    @Test
    void withoutAConnectedNumberTheStorefrontKeepsTheCode() throws Exception {
        assertThat(json(send("GET", null, base(sakura), null), "$.whatsapp")).isEqualTo("true");
        assertThat(send("DELETE", sakura.owner(), "/api/v1/dev/whatsapp/connection", null)).hasStatusOk();
        assertThat(json(send("GET", null, base(sakura), null), "$.whatsapp")).isEqualTo("false");
        assertThat(send("POST", null, base(sakura) + "/whatsapp-confirmations",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(phone))).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void theManagerEditsTheAutoReplyAndSeesTheLinksToShare() throws Exception {
        MvcTestResult got = send("GET", sakura.owner(), "/api/v1/whatsapp", null);
        assertThat(got).hasStatusOk();
        assertThat(json(got, "$.connected")).isEqualTo("true");
        assertThat(json(got, "$.displayPhone")).isEqualTo("1134567890");
        assertThat(json(got, "$.autoReply")).isEqualTo("true");
        assertThat(json(got, "$.customText")).isEqualTo("false");
        assertThat(json(got, "$.replyText")).startsWith("Oi! Este é o cardápio do Sakura Sushi");
        assertThat(json(got, "$.chatLink")).isEqualTo("https://wa.me/551134567890?text=Quero%20ver%20o%20card%C3%A1pio");
        assertThat(json(got, "$.menuLink")).endsWith("/d/" + sakura.slug());

        MvcTestResult updated = send("PUT", sakura.owner(), "/api/v1/whatsapp/auto-reply",
                "{\"autoReply\":true,\"replyText\":\"Peça por aqui:\\n\\nQualquer dúvida, chama.\"}");
        assertThat(updated).hasStatusOk();
        assertThat(json(updated, "$.customText")).isEqualTo("true");
        customerWrites(sakura, "Oi");
        assertThat(outbox().getFirst()).startsWith("Peça por aqui:\nhttp").endsWith("\n\nQualquer dúvida, chama.");

        assertThat(send("PUT", sakura.owner(), "/api/v1/whatsapp/auto-reply",
                "{\"autoReply\":true,\"replyText\":\"%s\"}".formatted("a".repeat(601))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("GET", null, "/api/v1/whatsapp", null)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void eachRestaurantSeesOnlyItsOwnWhatsAppAndNumbersAreNotShared() throws Exception {
        Restaurant tanuki = newRestaurant("Tanuki Lámen");
        assertThat(json(send("GET", tanuki.owner(), "/api/v1/whatsapp", null), "$.connected")).isEqualTo("false");
        assertThat(send("PUT", tanuki.owner(), "/api/v1/whatsapp/auto-reply",
                "{\"autoReply\":false,\"replyText\":null}")).hasStatusOk();
        assertThat(json(send("GET", sakura.owner(), "/api/v1/whatsapp", null), "$.autoReply")).isEqualTo("true");

        // O número da Sakura não pode ir para outro restaurante.
        assertThat(send("PUT", tanuki.owner(), "/api/v1/dev/whatsapp/connection",
                "{\"phoneNumberId\":\"%s\",\"displayPhone\":\"(11) 3456-7890\"}".formatted(sakura.phoneNumberId())))
                .hasStatus(HttpStatus.CONFLICT);

        // A confirmação começada na Sakura não existe na Tanuki.
        openDelivery(tanuki);
        connect(tanuki);
        String pollToken = json(send("POST", null, base(sakura) + "/whatsapp-confirmations",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(phone)), "$.pollToken");
        assertThat(send("POST", null, base(tanuki) + "/whatsapp-confirmations/poll",
                "{\"pollToken\":\"%s\"}".formatted(pollToken))).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        // E a mensagem com o código no número da Tanuki não confirma a da Sakura.
        String message = json(send("POST", null, base(sakura) + "/whatsapp-confirmations",
                "{\"phone\":\"%s\",\"name\":\"João\"}".formatted(phone)), "$.message");
        customerWrites(tanuki, message);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM whatsapp_confirmation WHERE establishment_id = ? AND confirmed_at IS NOT NULL
                """, Integer.class, sakura.establishmentId())).isZero();
    }
}
