package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.application.port.out.geo.PostalCodePort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * O simulador local do CEP, do mapa e das rotas (app.geo.provider=fake), para desenvolver e testar sem
 * as contas do Google e do OpenRouteService. Respostas fixas e previsíveis:
 * <ul>
 *   <li>CEP: todo CEP existe, numa rua de teste de São Paulo; os que começam com 999 não existem;</li>
 *   <li>endereço: um ponto perto da Praça da Sé, que muda com o texto (até uns 3 km); com
 *       "inexistente" no texto, não acha;</li>
 *   <li>rota: a linha reta vezes 1,3 (as ruas não são retas); acima de 100 km, sem rota.</li>
 * </ul>
 * Como o resultado é inventado, só sobe com um banco local (a mesma trava da caixa de saída).
 */
@Component
@ConditionalOnProperty(prefix = "app.geo", name = "provider", havingValue = "fake")
class FakeGeo implements PostalCodePort, GeocodingPort, RoutingPort {

    static final GeoPoint CENTER = new GeoPoint(-23.5505, -46.6333);
    static final double ROUTE_FACTOR = 1.3;
    private static final double MAX_OFFSET_DEGREES = 0.025;
    private static final Set<String> LOCAL_DATABASE_HOSTS = Set.of("localhost", "127.0.0.1", "postgres");

    FakeGeo(ObjectProvider<JdbcConnectionDetails> database) {
        JdbcConnectionDetails details = database.getIfAvailable();
        if (!isLocalDatabase(details == null ? null : details.getJdbcUrl())) {
            throw new IllegalStateException("app.geo.provider=fake só vale com um banco local");
        }
    }

    @Override
    public Optional<PostalAddress> find(PostalCode postalCode) {
        if (postalCode.value().startsWith("999")) {
            return Optional.empty();
        }
        return Optional.of(new PostalAddress(postalCode, "Rua de Teste " + postalCode.value().substring(5), "Centro",
                "São Paulo", "SP"));
    }

    @Override
    public Optional<GeoPoint> locate(String address) {
        if (address.toLowerCase().contains("inexistente")) {
            return Optional.empty();
        }
        int hash = address.toLowerCase().strip().hashCode();
        double dLat = ((hash & 0xFFFF) / 65535.0 - 0.5) * 2 * MAX_OFFSET_DEGREES;
        double dLon = (((hash >>> 16) & 0xFFFF) / 65535.0 - 0.5) * 2 * MAX_OFFSET_DEGREES;
        return Optional.of(new GeoPoint(CENTER.latitude() + dLat, CENTER.longitude() + dLon));
    }

    @Override
    public OptionalInt distanceMeters(GeoPoint from, GeoPoint to) {
        double meters = from.straightDistanceTo(to) * ROUTE_FACTOR;
        return meters > 100_000 ? OptionalInt.empty() : OptionalInt.of((int) Math.round(meters));
    }

    static boolean isLocalDatabase(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:")) {
            return false;
        }
        String host = URI.create(jdbcUrl.substring("jdbc:".length())).getHost();
        return host != null && LOCAL_DATABASE_HOSTS.contains(host);
    }
}
