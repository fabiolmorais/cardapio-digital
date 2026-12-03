package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os lugares do delivery e o canal da comanda (ADR 0016, etapa D1.2): ligar o delivery cria o setor
 * Delivery e os lugares Delivery e Retirada, uma vez só, fora das telas do salão; e o produto
 * ganha "disponível no delivery".
 */
@IntegrationTest
class DeliveryPlacesFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final String ENABLE = """
            {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX"],
             "autoAccept":false,"payOnPickupKnownOnly":false,"hours":[]}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String owner, UUID establishmentId) {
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
        return new Restaurant(json(login, "$.accessToken"), UUID.fromString(json(login, "$.establishment.id")));
    }

    private MvcTestResult send(String method, String token, String uri, String body) {
        var request = switch (method) {
            case "PUT" -> mvc.put().uri(uri);
            case "POST" -> mvc.post().uri(uri);
            case "PATCH" -> mvc.patch().uri(uri);
            default -> mvc.get().uri(uri);
        };
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.exchange();
    }

    private static String json(MvcTestResult result, String path) throws Exception {
        return String.valueOf((Object) JsonPath.read(result.getResponse().getContentAsString(), path));
    }

    private List<Map<String, Object>> places(UUID establishmentId) {
        return jdbc.queryForList("""
                SELECT d.id, d.label, d.kind, d.active, s.name AS sector, s.kind AS sector_kind
                  FROM dining_table d JOIN sector s ON s.id = d.sector_id
                 WHERE d.establishment_id = ? AND d.kind IN ('DELIVERY', 'PICKUP')
                 ORDER BY d.kind
                """, establishmentId);
    }

    private UUID place(String kind) {
        return jdbc.queryForObject("SELECT id FROM dining_table WHERE establishment_id = ? AND kind = ?", UUID.class,
                sakura.establishmentId(), kind);
    }

    @Test
    void turningDeliveryOnCreatesTheDeliverySectorAndPlacesOnlyOnce() throws Exception {
        assertThat(places(sakura.establishmentId())).isEmpty();

        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        List<Map<String, Object>> created = places(sakura.establishmentId());
        assertThat(created).extracting(p -> p.get("kind"), p -> p.get("label"), p -> p.get("sector"),
                        p -> p.get("sector_kind"))
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("DELIVERY", "Delivery", "Delivery", "DELIVERY"),
                        org.assertj.core.groups.Tuple.tuple("PICKUP", "Retirada", "Delivery", "DELIVERY"));

        // Salvar de novo, desligar e ligar outra vez reaproveita os mesmos lugares.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings",
                ENABLE.replace("\"enabled\":true", "\"enabled\":false"))).hasStatusOk();
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        assertThat(places(sakura.establishmentId())).extracting(p -> p.get("id"))
                .containsExactlyElementsOf(created.stream().map(p -> p.get("id")).toList());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sector WHERE establishment_id = ? AND kind = 'DELIVERY'",
                Integer.class, sakura.establishmentId())).isEqualTo(1);
    }

    @Test
    void theDeliveryPlacesStayOutOfTheFloorScreens() throws Exception {
        // Um setor do salão chamado "Delivery" e uma mesa "Retirada" não atrapalham os do sistema.
        String sector = json(send("POST", sakura.owner(), "/api/v1/sectors", "{\"name\":\"Delivery\"}"), "$.id");
        assertThat(send("POST", sakura.owner(), "/api/v1/tables",
                "{\"label\":\"Retirada\",\"sectorId\":\"%s\"}".formatted(sector))).hasStatus(HttpStatus.CREATED);
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        UUID delivery = place("DELIVERY");

        // Mesas e QR Codes, setores, o mapa ao vivo e o plano não veem o delivery.
        MvcTestResult tables = send("GET", sakura.owner(), "/api/v1/tables?size=100", null);
        assertThat((List<String>) JsonPath.read(tables.getResponse().getContentAsString(), "$.content[*].kind"))
                .containsOnly("TABLE");
        MvcTestResult sectors = send("GET", sakura.owner(), "/api/v1/sectors?size=100", null);
        assertThat((List<String>) JsonPath.read(sectors.getResponse().getContentAsString(), "$.content[*].id"))
                .containsExactly(sector);
        MvcTestResult live = send("GET", sakura.owner(), "/api/v1/live/floor", null);
        assertThat(live.getResponse().getContentAsString()).doesNotContain(delivery.toString());

        // Editar, imprimir o QR Code ou trocar o QR do lugar do delivery: para o salão, ele não existe.
        assertThat(send("PATCH", sakura.owner(), "/api/v1/tables/" + delivery, "{\"label\":\"Moto\"}"))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("GET", sakura.owner(), "/api/v1/tables/" + delivery + "/display?format=PNG", null))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(send("POST", sakura.owner(), "/api/v1/tables/" + delivery + "/token-rotation", null))
                .hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        // Nem se cria um à mão.
        assertThat(send("POST", sakura.owner(), "/api/v1/tables",
                "{\"label\":\"Moto\",\"sectorId\":\"%s\",\"kind\":\"PICKUP\"}".formatted(sector)))
                .hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void theStaffDoesNotOrderOnTheDeliveryPlaces() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        String category = json(send("POST", sakura.owner(), "/api/v1/menu-categories", "{\"name\":\"Temakis\"}"),
                "$.id");
        String product = json(send("POST", sakura.owner(), "/api/v1/products", """
                {"categoryId":"%s","name":"Temaki","priceCents":3290,"featured":false,"available":true}
                """.formatted(category)), "$.id");

        for (String kind : List.of("DELIVERY", "PICKUP")) {
            UUID place = place(kind);
            assertThat(send("GET", sakura.owner(), "/api/v1/tables/" + place + "/staff-order", null))
                    .hasStatus(HttpStatus.NOT_FOUND);
            assertThat(send("POST", sakura.owner(), "/api/v1/tables/" + place + "/orders", """
                    {"clientRequestId":"%s","items":[{"productId":"%s","quantity":1}],"round":false}
                    """.formatted(UUID.randomUUID(), product))).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tab WHERE establishment_id = ?", Integer.class,
                sakura.establishmentId())).isZero();
    }

    @Test
    void theProductSaysWhetherItGoesOnTheDeliveryMenu() throws Exception {
        String category = json(send("POST", sakura.owner(), "/api/v1/menu-categories", "{\"name\":\"Sobremesas\"}"),
                "$.id");
        // Sem informar, vai para o delivery (o padrão).
        MvcTestResult created = send("POST", sakura.owner(), "/api/v1/products", """
                {"categoryId":"%s","name":"Pudim","priceCents":1490,"featured":false,"available":true}
                """.formatted(category));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(json(created, "$.availableForDelivery")).isEqualTo("true");

        // O sorvete não viaja bem: fica só no salão.
        String id = json(created, "$.id");
        MvcTestResult edited = send("PUT", sakura.owner(), "/api/v1/products/" + id, """
                {"categoryId":"%s","name":"Sorvete","priceCents":1490,"featured":false,"available":true,
                 "availableForDelivery":false}
                """.formatted(category));
        assertThat(edited).hasStatusOk();
        assertThat(json(edited, "$.availableForDelivery")).isEqualTo("false");
        MvcTestResult list = send("GET", sakura.owner(), "/api/v1/products?size=50", null);
        assertThat(json(list, "$.content[0].availableForDelivery")).isEqualTo("false");

        // Outro restaurante não edita o produto (404), e o do Sakura continua como estava.
        Restaurant other = newRestaurant("Outro Sushi");
        String otherCategory = json(send("POST", other.owner(), "/api/v1/menu-categories", "{\"name\":\"X\"}"),
                "$.id");
        assertThat(send("PUT", other.owner(), "/api/v1/products/" + id, """
                {"categoryId":"%s","name":"Sorvete","priceCents":1490,"featured":false,"available":true,
                 "availableForDelivery":true}
                """.formatted(otherCategory))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("SELECT available_for_delivery FROM product WHERE id = ?::uuid",
                Boolean.class, id)).isFalse();
    }

    @Test
    void eachRestaurantGetsItsOwnDeliveryPlaces() throws Exception {
        Restaurant other = newRestaurant("Outro Sushi");
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        assertThat(places(other.establishmentId())).isEmpty();
        assertThat(send("PUT", other.owner(), "/api/v1/delivery-settings", ENABLE)).hasStatusOk();
        assertThat(places(other.establishmentId())).hasSize(2)
                .extracting(p -> p.get("id")).doesNotContainAnyElementsOf(
                        places(sakura.establishmentId()).stream().map(p -> p.get("id")).toList());
        // O lugar do Sakura não abre para o outro restaurante.
        assertThat(send("GET", other.owner(), "/api/v1/tables/" + place("PICKUP") + "/staff-order", null))
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}
