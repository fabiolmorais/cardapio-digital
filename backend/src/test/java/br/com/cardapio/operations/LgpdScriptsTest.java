package br.com.cardapio.operations;

import br.com.cardapio.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os scripts de LGPD (docs/operacao): os mesmos arquivos que rodamos com o psql, trocando a
 * variável :'slug'. Dois restaurantes: o pedido de um nunca mexe no outro.
 */
@IntegrationTest
class LgpdScriptsTest {

    private static final String PASSWORD = "sushi2026bom";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    record Restaurant(String email, String owner, String slug, String qr) {
    }

    private Restaurant sakura;
    private Restaurant tanuki;

    @BeforeEach
    void twoRestaurants() throws Exception {
        sakura = newRestaurant("Pastel do Carlos");
        tanuki = newRestaurant("Pastel da Ana");
    }

    private Restaurant newRestaurant(String waiter) throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@teste.com";
        MvcTestResult signup = send("POST", null, "/api/v1/signup", """
                {"establishmentName":"Restaurante %s","ownerName":"Marina","document":"11.222.333/0001-81",
                 "whatsapp":"(11) 98765-4321","email":"%s","password":"%s","acceptedTerms":true}
                """.formatted(UUID.randomUUID(), email, PASSWORD));
        String owner = json(login(email), "$.accessToken");
        send("POST", owner, "/api/v1/team-members", "{\"name\":\"%s\",\"role\":\"STAFF\",\"pin\":\"258014\"}"
                .formatted(waiter));
        String sector = json(send("POST", owner, "/api/v1/sectors", "{\"name\":\"Salão\"}"), "$.id");
        String qr = json(send("POST", owner, "/api/v1/tables",
                "{\"label\":\"04\",\"sectorId\":\"%s\"}".formatted(sector)), "$.publicToken");
        // A comanda do balcão guarda como chamar o cliente (ADR 0015): dado pessoal, ainda que informal.
        String counter = json(send("POST", owner, "/api/v1/tables",
                "{\"label\":\"Balcão\",\"sectorId\":\"%s\",\"kind\":\"COUNTER\"}".formatted(sector)), "$.id");
        send("POST", owner, "/api/v1/counter-tabs",
                "{\"counterId\":\"%s\",\"name\":\"Cliente de %s\",\"card\":\"77\"}".formatted(counter, waiter));
        String category = json(send("POST", owner, "/api/v1/menu-categories", "{\"name\":\"Pastéis\"}"), "$.id");
        send("POST", owner, "/api/v1/products", """
                {"categoryId":"%s","name":"Pastel de queijo","priceCents":1290,"featured":false,"available":true}
                """.formatted(category));
        String slug = json(signup, "$.slug");
        deliveryCustomer(slug, "Cliente " + waiter);
        return new Restaurant(email, owner, slug, qr);
    }

    /**
     * O cliente do delivery (ADR 0016), com o celular identificado e um código pendente. Direto no
     * banco: o fluxo pela API (horário, pagamento, código) já tem o teste dele.
     */
    private void deliveryCustomer(String slug, String name) {
        UUID establishment = jdbc.queryForObject("SELECT id FROM establishment WHERE slug = ?", UUID.class, slug);
        UUID customer = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO customer (id, establishment_id, phone, name, created_at, last_seen_at)
                VALUES (?, ?, '11912344321', ?, now(), now())""", customer, establishment, name);
        jdbc.update("""
                INSERT INTO customer_session (id, establishment_id, customer_id, token_hash, created_at, expires_at)
                VALUES (?, ?, ?, ?, now(), now() + interval '90 days')""",
                UUID.randomUUID(), establishment, customer, UUID.randomUUID().toString());
        jdbc.update("""
                INSERT INTO phone_verification (id, establishment_id, phone, name, code_hash, created_at, expires_at)
                VALUES (?, ?, '11912344321', ?, 'hash', now(), now() + interval '10 minutes')""",
                UUID.randomUUID(), establishment, name);
        // O endereço de entrega salvo (D2.1), com o pino.
        UUID address = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO customer_address (id, establishment_id, customer_id, postal_code, street, number,
                                              neighborhood, city, state, latitude, longitude, pin_confirmed_at,
                                              active, created_at, last_used_at)
                VALUES (?, ?, ?, '01310100', ?, '1000', 'Bela Vista', 'São Paulo', 'SP', -23.56, -46.65, now(),
                        true, now(), now())""",
                address, establishment, customer, "Rua de " + name);
        // Um pedido de entrega (D2.2), com a cópia do endereço e o ponto.
        UUID table = jdbc.queryForObject(
                "SELECT id FROM dining_table WHERE establishment_id = ? LIMIT 1", UUID.class, establishment);
        UUID tab = UUID.randomUUID();
        UUID order = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO tab (id, establishment_id, table_id, status, opened_at, channel, customer_name)
                VALUES (?, ?, ?, 'OPEN', now(), 'DELIVERY', ?)""", tab, establishment, table, name);
        jdbc.update("""
                INSERT INTO customer_order (id, establishment_id, tab_id, table_id, number, status, created_at,
                                            customer_id)
                VALUES (?, ?, ?, ?, 1, 'SENT', now(), ?)""", order, establishment, tab, table, customer);
        jdbc.update("""
                INSERT INTO delivery_order (id, establishment_id, tab_id, order_id, customer_id, kind, status,
                                            public_token, payment_method, total_cents, delivery_fee_cents,
                                            customer_address_id, address_text, address_reference, latitude,
                                            longitude, distance_m, prep_minutes, placed_at)
                VALUES (?, ?, ?, ?, ?, 'DELIVERY', 'RECEIVED', ?, 'PIX', 1290, 700, ?, ?, 'portão azul', -23.56,
                        -46.65, 2300, 30, now())""",
                UUID.randomUUID(), establishment, tab, order, customer, UUID.randomUUID().toString(), address,
                "Rua de " + name + ", 1000 - Bela Vista, São Paulo/SP");
        // O WhatsApp (D1.4): o número conectado, a conversa, o link da resposta e a confirmação.
        jdbc.update("""
                INSERT INTO whatsapp_account (id, establishment_id, phone_number_id, display_phone, connected_at,
                                              auto_reply, updated_at)
                VALUES (?, ?, ?, '1134567890', now(), true, now())""",
                UUID.randomUUID(), establishment, String.valueOf(Math.abs(establishment.getMostSignificantBits())));
        jdbc.update("""
                INSERT INTO whatsapp_conversation (id, establishment_id, phone, last_inbound_at)
                VALUES (?, ?, '11912344321', now())""", UUID.randomUUID(), establishment);
        jdbc.update("""
                INSERT INTO customer_link (id, establishment_id, phone, name, token_hash, created_at, expires_at)
                VALUES (?, ?, '11912344321', ?, ?, now(), now() + interval '12 hours')""",
                UUID.randomUUID(), establishment, name, UUID.randomUUID().toString());
        jdbc.update("""
                INSERT INTO whatsapp_confirmation (id, establishment_id, phone, name, code_hash, poll_token_hash,
                                                   created_at, expires_at)
                VALUES (?, ?, '11912344321', ?, 'hash', ?, now(), now() + interval '10 minutes')""",
                UUID.randomUUID(), establishment, name, UUID.randomUUID().toString());
    }

    private int count(String table, String slug) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table
                + " x JOIN establishment e ON e.id = x.establishment_id WHERE e.slug = ?", Integer.class, slug);
    }

    private MvcTestResult login(String email) {
        return send("POST", null, "/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD));
    }

    private MvcTestResult send(String method, String token, String uri, String body) {
        var request = "POST".equals(method) ? mvc.post().uri(uri) : mvc.get().uri(uri);
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.exchange();
    }

    private static String json(MvcTestResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }

    private static String script(String name) throws Exception {
        return Files.readString(Path.of("../docs/operacao/" + name));
    }

    /**
     * Roda o script inteiro (ele abre e fecha a própria transação). Se falhar no meio, desfaz: a
     * conexão volta para o pool limpa, e um erro aqui não derruba os outros testes.
     */
    private void run(String sql) {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            } catch (SQLException e) {
                try (Statement rollback = connection.createStatement()) {
                    rollback.execute("ROLLBACK");
                }
                throw e;
            }
            return null;
        });
    }

    private List<String> export(String slug) throws Exception {
        return jdbc.queryForList(script("exportar-dados.sql").replace(":'slug'", "?"), String.class, slug);
    }

    @Test
    void theExportBringsEverythingOfTheRestaurantAndNothingOfTheOther() throws Exception {
        String data = export(sakura.slug()).getFirst();

        assertThat(JsonPath.<String>read(data, "$.empresa.email")).isEqualTo(sakura.email());
        assertThat(JsonPath.<List<String>>read(data, "$.equipe[*].nome")).containsExactly("Marina", "Pastel do Carlos");
        assertThat(JsonPath.<List<String>>read(data, "$.mesas[*].mesa")).containsExactly("04", "Balcão");
        assertThat(JsonPath.<List<String>>read(data, "$.mesas[*].tipo")).containsExactly("TABLE", "COUNTER");
        // A comanda do balcão e a do pedido de entrega.
        assertThat(JsonPath.<List<String>>read(data, "$.comandas[*].cliente"))
                .containsExactly("Cliente de Pastel do Carlos", "Cliente Pastel do Carlos");
        assertThat(JsonPath.<List<String>>read(data, "$.comandas[*].cartao")).containsExactly("77", null);
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[0].pedidos[*].endereco_entrega"))
                .containsExactly("Rua de Cliente Pastel do Carlos, 1000 - Bela Vista, São Paulo/SP");
        assertThat(JsonPath.<List<String>>read(data, "$.cardapio[0].produtos[*].nome")).containsExactly("Pastel de queijo");
        assertThat(JsonPath.<String>read(data, "$.assinatura.plano")).isEqualTo("Pro");
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[*].nome")).containsExactly("Cliente Pastel do Carlos");
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[*].telefone")).containsExactly("11912344321");
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[0].enderecos[*].rua"))
                .containsExactly("Rua de Cliente Pastel do Carlos");
        assertThat(data).doesNotContain(tanuki.email()).doesNotContain("Pastel da Ana")
                .doesNotContain("password").doesNotContain("pin");
        assertThat(export("slug-que-nao-existe")).isEmpty();
    }

    @Test
    void anonymizingErasesThePeopleAndClosesTheRestaurantButNotTheOther() throws Exception {
        // O slug vem do cadastro (só letras, números e hífen): pode ir direto no texto do script.
        assertThat(sakura.slug()).matches("[a-z0-9-]+");
        run(script("anonimizar-restaurante.sql").replace(":'slug'", "'" + sakura.slug() + "'"));

        assertThat(login(sakura.email())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(send("GET", null, "/api/v1/public/tables/" + sakura.qr(), null)).hasStatus(HttpStatus.NOT_FOUND);
        String data = export(sakura.slug()).getFirst();
        assertThat(data).doesNotContain(sakura.email()).doesNotContain("Marina").doesNotContain("Pastel do Carlos")
                .doesNotContain("98765");
        assertThat(JsonPath.<String>read(data, "$.empresa.documento")).isEqualTo("00000000000000");
        assertThat(JsonPath.<String>read(data, "$.restaurante.nome")).isEqualTo("Restaurante anonimizado");
        assertThat(JsonPath.<List<String>>read(data, "$.equipe[*].nome"))
                .containsExactly("Pessoa anonimizada", "Pessoa anonimizada");
        assertThat(JsonPath.<String>read(data, "$.assinatura.status")).isEqualTo("CANCELED");
        assertThat(JsonPath.<List<String>>read(data, "$.comandas[*].cliente"))
                .containsExactly("Cliente anonimizado", "Cliente anonimizado");
        assertThat(JsonPath.<List<Object>>read(data, "$.comandas[*].cartao")).containsExactly(null, null);
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[*].nome")).containsExactly("Cliente anonimizado");
        assertThat(JsonPath.<List<Object>>read(data, "$.clientes[*].telefone")).containsExactly((Object) null);
        assertThat(count("customer_session", sakura.slug())).isZero();
        assertThat(count("customer_address", sakura.slug())).isZero();
        // O pedido de entrega fica, sem o endereço nem o ponto; a taxa continua.
        assertThat(JsonPath.<List<String>>read(data, "$.clientes[0].pedidos[*].endereco_entrega"))
                .containsExactly("Endereço anonimizado");
        assertThat(JsonPath.<List<Object>>read(data, "$.clientes[0].pedidos[*].referencia_entrega"))
                .containsExactly((Object) null);
        assertThat(JsonPath.<List<Integer>>read(data, "$.clientes[0].pedidos[*].taxa_entrega_centavos"))
                .containsExactly(700);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM delivery_order d JOIN establishment e ON e.id = d.establishment_id
                 WHERE e.slug = ? AND d.latitude IS NOT NULL""", Integer.class, sakura.slug())).isZero();
        assertThat(count("phone_verification", sakura.slug())).isZero();
        assertThat(count("whatsapp_account", sakura.slug())).isZero();
        assertThat(count("whatsapp_conversation", sakura.slug())).isZero();
        assertThat(count("customer_link", sakura.slug())).isZero();
        assertThat(count("whatsapp_confirmation", sakura.slug())).isZero();
        // O cardápio é dado do negócio, não da pessoa: fica.
        assertThat(JsonPath.<List<String>>read(data, "$.cardapio[0].produtos[*].nome")).containsExactly("Pastel de queijo");

        // O outro restaurante continua igual.
        assertThat(login(tanuki.email())).hasStatusOk();
        assertThat(send("GET", null, "/api/v1/public/tables/" + tanuki.qr(), null)).hasStatusOk();
        assertThat(export(tanuki.slug()).getFirst()).contains(tanuki.email()).contains("Pastel da Ana")
                .contains("11912344321");
        assertThat(count("customer_session", tanuki.slug())).isOne();
        assertThat(count("customer_address", tanuki.slug())).isOne();
        assertThat(export(tanuki.slug()).getFirst()).contains("Rua de Cliente Pastel da Ana, 1000");
        assertThat(count("phone_verification", tanuki.slug())).isOne();
        assertThat(count("whatsapp_account", tanuki.slug())).isOne();
        assertThat(count("whatsapp_conversation", tanuki.slug())).isOne();
        assertThat(count("customer_link", tanuki.slug())).isOne();
        assertThat(count("whatsapp_confirmation", tanuki.slug())).isOne();
    }
}
