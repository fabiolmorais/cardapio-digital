package br.com.cardapio.adapter.out.security;

import br.com.cardapio.domain.account.model.PasswordHash;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BCryptPasswordHasherTest {

    /** O ambiente da aplicação e o endereço do banco que ela usa. */
    private record Setup(MockEnvironment environment, String url) {
    }

    private static Setup environment(String cost, String url, String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        if (cost != null) {
            environment.setProperty("app.security.password-hash-cost", cost);
        }
        environment.setActiveProfiles(profiles);
        return new Setup(environment, url);
    }

    private static String hashWith(Setup setup) {
        int cost = BCryptPasswordHasher.costFor(setup.environment(), setup::url);
        return new BCryptPasswordHasher(cost).hash("sushi2026bom").value();
    }

    @Test
    void productionUsesCost12() {
        String hash = hashWith(environment(null, "jdbc:postgresql://ep-exemplo.sa-east-1.aws.neon.tech/cardapio"));

        assertThat(hash).startsWith("$2a$12$");
        assertThat(new BCryptPasswordHasher(BCryptPasswordHasher.PRODUCTION_COST)
                .matches("sushi2026bom", new PasswordHash(hash))).isTrue();
    }

    @Test
    void testsAndE2eUseACheapCostOnALocalDatabase() {
        assertThat(hashWith(environment("4", "jdbc:postgresql://localhost:54321/test", "test"))).startsWith("$2a$04$");
        assertThat(hashWith(environment("4", "jdbc:postgresql://postgres:5432/cardapio", "e2e"))).startsWith("$2a$04$");
        assertThat(hashWith(environment("4", "jdbc:postgresql://127.0.0.1:5432/cardapio", "e2e"))).startsWith("$2a$04$");
    }

    @Test
    void aCheapCostWithoutTheProfileStopsTheStartup() {
        assertThatThrownBy(() -> hashWith(environment("4", "jdbc:postgresql://localhost:5432/cardapio")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> hashWith(environment("4", "jdbc:postgresql://localhost:5432/cardapio", "prod")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aCheapCostOnAProductionDatabaseStopsTheStartupEvenWithTheProfile() {
        assertThatThrownBy(() -> hashWith(environment("4",
                "jdbc:postgresql://ep-exemplo.sa-east-1.aws.neon.tech/cardapio?sslmode=require", "e2e")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> hashWith(environment("4", "", "e2e"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aHigherCostIsAlwaysAccepted() {
        assertThat(hashWith(environment("13", "jdbc:postgresql://ep-exemplo.neon.tech/cardapio"))).startsWith("$2a$13$");
    }
}
