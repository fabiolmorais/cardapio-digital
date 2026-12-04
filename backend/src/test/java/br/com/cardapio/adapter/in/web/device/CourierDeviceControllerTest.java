package br.com.cardapio.adapter.in.web.device;

import br.com.cardapio.application.port.out.device.DevicePort;
import br.com.cardapio.application.port.out.device.LinkedDevice;
import br.com.cardapio.domain.device.model.Device;
import br.com.cardapio.domain.device.model.DeviceSecretHash;
import br.com.cardapio.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O celular do entregador (D3.1): vinculado a vários restaurantes, um cookie por vínculo, PIN só
 * de entregador, e o entregador sem acesso às telas da equipe.
 */
@IntegrationTest
class CourierDeviceControllerTest {

    private static final String PASSWORD = "sushi2026bom";
    private static final String PIN = "471203";
    private static final String COURIERS = "/api/v1/auth/courier-devices";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    DevicePort devices;

    @Autowired
    TransactionTemplate transactions;

    record Owner(String token, UUID establishmentId, String name) {
    }

    /** O vínculo como o celular o guarda: o id do aparelho e o cookie courier_<id>. */
    record Link(String deviceId, Cookie cookie) {
    }

    private Owner sakura;
    private Owner bistro;
    private String jonasAtSakura;
    private Link sakuraLink;

    @BeforeEach
    void courierLinkedToSakura() throws Exception {
        sakura = newRestaurant("Sakura Sushi");
        bistro = newRestaurant("Bistrô Aurora");
        jonasAtSakura = addMember(sakura, "Jonas", "COURIER");
        sakuraLink = linkCourierPhone(sakura);
    }

    private Owner newRestaurant(String name) throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@teste.com";
        String establishment = name + " " + UUID.randomUUID();
        String signup = """
                {"establishmentName":"%s","ownerName":"Marina","document":"11.222.333/0001-81",
                 "whatsapp":"(11) 98765-4321","email":"%s","password":"%s","acceptedTerms":true}
                """.formatted(establishment, email, PASSWORD);
        assertThat(post(null, "/api/v1/signup", signup)).hasStatus(HttpStatus.CREATED);
        MvcTestResult login = post(null, "/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD));
        return new Owner(json(login, "$.accessToken"), UUID.fromString(json(login, "$.establishment.id")),
                establishment);
    }

    private String addMember(Owner owner, String name, String role) throws Exception {
        MvcTestResult added = post(owner.token(), "/api/v1/team-members",
                "{\"name\":\"%s\",\"role\":\"%s\",\"pin\":\"%s\"}".formatted(name, role, PIN));
        assertThat(added).hasStatus(HttpStatus.CREATED);
        return json(added, "$.id");
    }

    /** Abre o pedido no celular, o dono vincula como entregador e o celular busca o token. */
    private MvcTestResult claimLinked(Owner owner, String type) throws Exception {
        MvcTestResult started = post(null, "/api/v1/device-pairings", "");
        assertThat(post(owner.token(), "/api/v1/devices", """
                {"code":"%s","name":"Celular %s","type":"%s"}""".formatted(json(started, "$.code"), type, type)))
                .hasStatus(HttpStatus.CREATED);
        return post(null, "/api/v1/device-pairings/" + json(started, "$.id") + "/claim",
                "{\"secret\":\"%s\"}".formatted(json(started, "$.secret")));
    }

    private Link linkCourierPhone(Owner owner) throws Exception {
        MvcTestResult claimed = claimLinked(owner, "COURIER");
        String deviceId = json(claimed, "$.device.id");
        return new Link(deviceId, claimed.getResponse().getCookie("courier_" + deviceId));
    }

    private MvcTestResult post(String token, String uri, String body) {
        var request = mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(body);
        return (token == null ? request : request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)).exchange();
    }

    private MvcTestResult get(String token, String uri) {
        return mvc.get().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange();
    }

    private MvcTestResult onPhone(String uri, Cookie... cookies) {
        var request = mvc.get().uri(uri);
        return (cookies.length == 0 ? request : request.cookie(cookies)).exchange();
    }

    private MvcTestResult pin(Link link, String memberId) {
        return mvc.post().uri("/api/v1/auth/pin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":\"%s\",\"pin\":\"%s\",\"courierDeviceId\":\"%s\"}"
                        .formatted(memberId, PIN, link.deviceId()))
                .cookie(link.cookie()).exchange();
    }

    private static String json(MvcTestResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }

    @Test
    void onePhoneLinkedToTwoRestaurantsKeepsOneCookieForEach() throws Exception {
        MvcTestResult claimed = claimLinked(bistro, "COURIER");
        String bistroDevice = json(claimed, "$.device.id");
        assertThat(claimed).bodyJson().extractingPath("$.device.type").isEqualTo("COURIER");
        // Não usa o device_token: o celular pode ser também de garçom de outro restaurante.
        assertThat(claimed.getResponse().getCookie(DeviceTokenCookie.NAME)).isNull();
        assertThat(claimed.getResponse().getHeader(HttpHeaders.SET_COOKIE)).startsWith("courier_" + bistroDevice + "=")
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth", "Max-Age=");
        Link bistroLink = new Link(bistroDevice, claimed.getResponse().getCookie("courier_" + bistroDevice));
        assertThat(claimed.getResponse().getContentAsString()).doesNotContain(bistroLink.cookie().getValue());

        MvcTestResult list = onPhone(COURIERS, sakuraLink.cookie(), bistroLink.cookie());
        assertThat(list).hasStatusOk();
        assertThat(list).bodyJson().extractingPath("$[*].establishmentName").asArray()
                .containsExactly(bistro.name(), sakura.name());
        assertThat(list).bodyJson().extractingPath("$[*].device.id").asArray()
                .containsExactly(bistroDevice, sakuraLink.deviceId());
        assertThat(list.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();

        // Cada tela do PIN usa o vínculo escolhido.
        MvcTestResult bistroDevicePage = onPhone("/api/v1/auth/device?courier=" + bistroDevice,
                sakuraLink.cookie(), bistroLink.cookie());
        assertThat(bistroDevicePage).bodyJson().extractingPath("$.establishmentName").isEqualTo(bistro.name());
        assertThat(onPhone("/api/v1/auth/device?courier=" + sakuraLink.deviceId(), sakuraLink.cookie(),
                bistroLink.cookie())).bodyJson().extractingPath("$.establishmentName").isEqualTo(sakura.name());
    }

    @Test
    void phoneWithoutCourierLinksGetsAnEmptyList() {
        MvcTestResult list = onPhone(COURIERS);
        assertThat(list).hasStatusOk();
        assertThat(list).bodyJson().extractingPath("$").asArray().isEmpty();
        // Um cookie com nome de vínculo e lixo dentro também não quebra nada; e é apagado.
        UUID unknown = UUID.randomUUID();
        MvcTestResult junk = onPhone(COURIERS, new Cookie("courier_" + unknown, "chutado"),
                new Cookie("courier_nao-e-uuid", "x"));
        assertThat(junk).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(junk.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).singleElement().asString()
                .startsWith("courier_" + unknown + "=;").contains("Max-Age=0");
    }

    @Test
    void courierPhoneListsAndAcceptsOnlyCouriers() throws Exception {
        String carlos = addMember(sakura, "Carlos", "STAFF");

        MvcTestResult members = onPhone("/api/v1/auth/device/team-members?courier=" + sakuraLink.deviceId(),
                sakuraLink.cookie());
        assertThat(members).hasStatusOk();
        assertThat(members).bodyJson().extractingPath("$.content[*].id").asArray().containsExactly(jonasAtSakura);

        MvcTestResult login = pin(sakuraLink, jonasAtSakura);
        assertThat(login).hasStatusOk();
        assertThat(login).bodyJson().extractingPath("$.userName").isEqualTo("Jonas");
        assertThat(login).bodyJson().extractingPath("$.establishment.role").isEqualTo("COURIER");
        assertThat(login).bodyJson().extractingPath("$.establishment.id").isEqualTo(sakura.establishmentId().toString());

        // O garçom não entra no celular do entregador.
        assertThat(pin(sakuraLink, carlos)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void courierDoesNotEnterOnTheWaiterPhoneNorShowsUpThere() throws Exception {
        String carlos = addMember(sakura, "Carlos", "STAFF");
        Cookie waiterPhone = claimLinked(sakura, "WAITER").getResponse().getCookie(DeviceTokenCookie.NAME);

        MvcTestResult members = onPhone("/api/v1/auth/device/team-members", waiterPhone);
        assertThat(members).bodyJson().extractingPath("$.content[*].id").asArray().containsExactly(carlos);

        MvcTestResult login = mvc.post().uri("/api/v1/auth/pin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":\"%s\",\"pin\":\"%s\"}".formatted(jonasAtSakura, PIN))
                .cookie(waiterPhone).exchange();
        assertThat(login).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void courierSessionDoesNotOpenTheTeamScreens() throws Exception {
        String courier = json(pin(sakuraLink, jonasAtSakura), "$.accessToken");

        assertThat(get(courier, "/api/v1/me")).hasStatusOk();
        assertThat(get(courier, "/api/v1/delivery-orders")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(courier, "/api/v1/tables")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(courier, "/api/v1/team-members")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(courier, "/api/v1/devices")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void unlinkingRemovesTheRestaurantFromThePhoneAndBlocksThePin() throws Exception {
        assertThat(mvc.delete().uri("/api/v1/devices/" + sakuraLink.deviceId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sakura.token()).exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult list = onPhone(COURIERS, sakuraLink.cookie());
        assertThat(list).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(list.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("courier_" + sakuraLink.deviceId() + "=;").contains("Max-Age=0", "Path=/api/v1/auth");
        assertThat(pin(sakuraLink, jonasAtSakura)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(onPhone("/api/v1/auth/device?courier=" + sakuraLink.deviceId(), sakuraLink.cookie()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Bug achado no e2e: o "visto agora" gravava o aparelho inteiro lido antes do desvínculo e o
     * religava. Agora grava só o last_seen_at, e só de aparelho ainda vinculado.
     */
    @Test
    void seenAtTheSameTimeAsTheUnlinkDoesNotLinkTheDeviceAgain() throws Exception {
        LinkedDevice stale = devices.findActiveByTokenHash(DeviceSecretHash.of(sakuraLink.cookie().getValue()))
                .orElseThrow();
        assertThat(mvc.delete().uri("/api/v1/devices/" + sakuraLink.deviceId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sakura.token()).exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        Device device = stale.device();
        transactions.executeWithoutResult(status ->
                devices.markSeen(device.establishmentId(), device.id(), Instant.now()));

        assertThat(onPhone(COURIERS, sakuraLink.cookie())).bodyJson().extractingPath("$").asArray().isEmpty();
    }

    /** Acesso entre restaurantes: o vínculo de um restaurante não deixa entrar o entregador de outro. */
    @Test
    void courierOfAnotherRestaurantCannotEnterThroughThisLink() throws Exception {
        String jonasAtBistro = addMember(bistro, "Jonas", "COURIER");
        Link bistroLink = linkCourierPhone(bistro);

        assertThat(pin(sakuraLink, jonasAtBistro)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(pin(bistroLink, jonasAtSakura)).hasStatus(HttpStatus.NOT_FOUND);
        // O id do vínculo de outro restaurante sem o cookie dele não vale nada.
        assertThat(mvc.post().uri("/api/v1/auth/pin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":\"%s\",\"pin\":\"%s\",\"courierDeviceId\":\"%s\"}"
                        .formatted(jonasAtBistro, PIN, bistroLink.deviceId()))
                .cookie(sakuraLink.cookie()).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
        // O dono do outro restaurante não desvincula o celular.
        assertThat(mvc.delete().uri("/api/v1/devices/" + sakuraLink.deviceId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bistro.token()).exchange())
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(onPhone(COURIERS, sakuraLink.cookie(), bistroLink.cookie())).bodyJson()
                .extractingPath("$[*].establishmentName").asArray().containsExactly(bistro.name(), sakura.name());
    }

    @Test
    void courierQrCodeOpensTheCourierAppAndKeepsItsOwnCookie() throws Exception {
        MvcTestResult invited = post(sakura.token(), "/api/v1/devices/invites", """
                {"name":"Celular do Jonas","type":"COURIER"}""");
        assertThat(invited).hasStatus(HttpStatus.CREATED);
        String url = json(invited, "$.url");
        assertThat(url).startsWith("http://localhost:3000/entregador#convite=");

        String[] parts = url.substring(url.indexOf("#convite=") + "#convite=".length()).split("\\.");
        MvcTestResult claimed = post(null, "/api/v1/device-pairings/" + parts[0] + "/claim",
                "{\"secret\":\"%s\"}".formatted(parts[1]));
        String deviceId = json(invited, "$.device.id");
        assertThat(claimed.getResponse().getCookie("courier_" + deviceId)).isNotNull();
        assertThat(claimed.getResponse().getCookie(DeviceTokenCookie.NAME)).isNull();
    }

    @Test
    void managerAddsCouriersToTheTeam() throws Exception {
        MvcTestResult team = get(sakura.token(), "/api/v1/team-members");
        assertThat(team).hasStatusOk();
        assertThat(team.getResponse().getContentAsString()).contains("\"role\":\"COURIER\"");
    }
}
