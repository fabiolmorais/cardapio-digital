package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.out.security.AccessTokenIssuer;
import br.com.cardapio.application.port.out.security.TokenSubject;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Role;
import br.com.cardapio.domain.account.model.UserId;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** As configurações do delivery (ADR 0016, etapa D1.1): ler, salvar, validar, quem pode e o isolamento. */
@IntegrationTest
class DeliverySettingsFlowTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final String VALID = """
            {"enabled":true,"pickupAddress":"Rua das Flores, 120","prepMinutes":25,"payOnPickup":["PIX","CASH"],
             "autoAccept":false,"payOnPickupKnownOnly":true,
             "hours":[{"day":"FRIDAY","opens":"18:00","closes":"00:30"},{"day":"SUNDAY","opens":"11:30","closes":"15:00"}]}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccessTokenIssuer tokenIssuer;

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

    private String staff(Restaurant restaurant, Role role) throws Exception {
        MvcTestResult added = send("POST", restaurant.owner(), "/api/v1/team-members",
                "{\"name\":\"Pessoa %s\",\"role\":\"%s\",\"pin\":\"258014\"}".formatted(role, role));
        assertThat(added).hasStatus(HttpStatus.CREATED);
        UUID userId = jdbc.queryForObject("SELECT user_id FROM membership WHERE id = ?::uuid", UUID.class,
                json(added, "$.id"));
        return tokenIssuer.issue(new TokenSubject(new UserId(userId), new EstablishmentId(restaurant.establishmentId()),
                role)).value();
    }

    private MvcTestResult send(String method, String token, String uri, String body) {
        var request = "PUT".equals(method) ? mvc.put().uri(uri) : "POST".equals(method) ? mvc.post().uri(uri)
                : mvc.get().uri(uri);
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

    @Test
    void aNewRestaurantSeesTheDefaultsAndSavesItsSettings() throws Exception {
        MvcTestResult defaults = send("GET", sakura.owner(), "/api/v1/delivery-settings", null);
        assertThat(defaults).hasStatusOk();
        assertThat(json(defaults, "$.enabled")).isEqualTo("false");
        assertThat(json(defaults, "$.prepMinutes")).isEqualTo("30");
        assertThat(json(defaults, "$.hours.length()")).isEqualTo("0");

        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID)).hasStatusOk();

        MvcTestResult saved = send("GET", sakura.owner(), "/api/v1/delivery-settings", null);
        assertThat(json(saved, "$.enabled")).isEqualTo("true");
        assertThat(json(saved, "$.pickupAddress")).isEqualTo("Rua das Flores, 120");
        assertThat(json(saved, "$.prepMinutes")).isEqualTo("25");
        assertThat((List<String>) JsonPath.read(saved.getResponse().getContentAsString(), "$.payOnPickup"))
                .containsExactly("PIX", "CASH");
        assertThat((List<String>) JsonPath.read(saved.getResponse().getContentAsString(), "$.hours[*].day"))
                .containsExactly("FRIDAY", "SUNDAY");
        assertThat(json(saved, "$.hours[0].closes")).isEqualTo("00:30");

        // Trocar os horários substitui a semana inteira.
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID.replace(
                ",{\"day\":\"SUNDAY\",\"opens\":\"11:30\",\"closes\":\"15:00\"}", ""))).hasStatusOk();
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings", null), "$.hours.length()"))
                .isEqualTo("1");
    }

    @Test
    void invalidSettingsAreRefusedWithTheReason() throws Exception {
        MvcTestResult noAddress = send("PUT", sakura.owner(), "/api/v1/delivery-settings",
                VALID.replace("\"pickupAddress\":\"Rua das Flores, 120\",", ""));
        assertThat(noAddress).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(json(noAddress, "$.detail")).contains("endereço de retirada");

        MvcTestResult crossing = send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID.replace(
                "{\"day\":\"SUNDAY\",\"opens\":\"11:30\",\"closes\":\"15:00\"}",
                "{\"day\":\"SATURDAY\",\"opens\":\"00:00\",\"closes\":\"02:00\"}"));
        assertThat(crossing).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID.replace("\"18:00\"", "\"25:00\"")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID.replace("25,", "200,")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        // Nada foi salvo.
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings", null), "$.enabled"))
                .isEqualTo("false");
    }

    @Test
    void onlyOwnerAndManagerTouchTheSettings() throws Exception {
        String manager = staff(sakura, Role.MANAGER);
        assertThat(send("PUT", manager, "/api/v1/delivery-settings", VALID)).hasStatusOk();
        for (Role role : List.of(Role.STAFF, Role.KITCHEN)) {
            String token = staff(sakura, role);
            assertThat(send("GET", token, "/api/v1/delivery-settings", null)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(send("PUT", token, "/api/v1/delivery-settings", VALID)).hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(send("GET", null, "/api/v1/delivery-settings", null)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /** Separação entre restaurantes: as configurações de um nunca aparecem para o outro. */
    @Test
    void anotherRestaurantNeverSeesTheseSettings() throws Exception {
        assertThat(send("PUT", sakura.owner(), "/api/v1/delivery-settings", VALID)).hasStatusOk();

        Restaurant other = newRestaurant("Cantina da Ana");
        MvcTestResult theirs = send("GET", other.owner(), "/api/v1/delivery-settings", null);
        assertThat(json(theirs, "$.enabled")).isEqualTo("false");
        assertThat(theirs.getResponse().getContentAsString()).doesNotContain("Rua das Flores");

        // Salvar no outro não mexe no Sakura.
        assertThat(send("PUT", other.owner(), "/api/v1/delivery-settings", VALID.replace("Rua das Flores, 120",
                "Avenida Brasil, 5"))).hasStatusOk();
        assertThat(json(send("GET", sakura.owner(), "/api/v1/delivery-settings", null), "$.pickupAddress"))
                .isEqualTo("Rua das Flores, 120");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delivery_hours WHERE establishment_id = ?",
                Integer.class, sakura.establishmentId())).isEqualTo(2);
    }
}
