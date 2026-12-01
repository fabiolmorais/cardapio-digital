package br.com.cardapio.adapter.out.security;

import br.com.cardapio.application.port.out.security.PasswordHasher;
import br.com.cardapio.domain.account.model.PasswordHash;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Set;
import java.util.function.Supplier;

@Component
class BCryptPasswordHasher implements PasswordHasher {

    /** Custo 12: em torno de 0,2 s por senha, caro para quem tenta adivinhar e aceitável no login. */
    static final int PRODUCTION_COST = 12;

    /** Os bancos de teste: o da máquina e o serviço "postgres" do CI. */
    private static final Set<String> LOCAL_DATABASE_HOSTS = Set.of("localhost", "127.0.0.1", "postgres");

    private final BCryptPasswordEncoder encoder;

    /**
     * O endereço do banco vem do JdbcConnectionDetails, que o Spring Boot preenche tanto pela
     * configuração (DB_URL) quanto pelo Testcontainers nos testes.
     */
    @Autowired
    BCryptPasswordHasher(Environment environment, ObjectProvider<JdbcConnectionDetails> database) {
        this(costFor(environment, () -> {
            JdbcConnectionDetails details = database.getIfAvailable();
            return details == null ? "" : details.getJdbcUrl();
        }));
    }

    BCryptPasswordHasher(int cost) {
        this.encoder = new BCryptPasswordEncoder(cost);
    }

    /**
     * O custo vem de app.security.password-hash-cost (padrão 12). Os testes usam 4 (2 ms por senha, e
     * não 260 ms), porque criam restaurantes, fazem login e cadastram PINs o tempo todo. Abaixo de 12, a
     * aplicação só sobe com o perfil "test" ou "e2e" e um banco local: um custo baixo por engano em
     * produção para a subida, em vez de enfraquecer as senhas em silêncio.
     */
    static int costFor(Environment environment, Supplier<String> databaseUrl) {
        int cost = environment.getProperty("app.security.password-hash-cost", Integer.class, PRODUCTION_COST);
        if (cost >= PRODUCTION_COST) {
            return cost;
        }
        if (!environment.matchesProfiles("test | e2e") || !isLocalDatabase(databaseUrl.get())) {
            throw new IllegalStateException("app.security.password-hash-cost abaixo de " + PRODUCTION_COST
                    + " só vale com o perfil test ou e2e e um banco local");
        }
        return cost;
    }

    private static boolean isLocalDatabase(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:")) {
            return false;
        }
        String host = URI.create(jdbcUrl.substring("jdbc:".length())).getHost();
        return host != null && LOCAL_DATABASE_HOSTS.contains(host);
    }

    @Override
    public PasswordHash hash(String rawPassword) {
        return new PasswordHash(encoder.encode(rawPassword));
    }

    @Override
    public boolean matches(String rawPassword, PasswordHash hash) {
        return encoder.matches(rawPassword, hash.value());
    }
}
