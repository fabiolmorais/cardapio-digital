package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerAddressTest {

    private static final EstablishmentId SAKURA = new EstablishmentId(UUID.randomUUID());
    private static final CustomerId JOAO = CustomerId.newId();
    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    private static final GeoPoint PIN = new GeoPoint(-23.5614, -46.6559);

    static AddressLines paulista() {
        return new AddressLines(new PostalCode("01310-100"), " Avenida  Paulista ", "1000", "apto 31", "Bela Vista",
                "São Paulo", "sp", "  ");
    }

    @Test
    void theWrittenAddressIsCleanedAndReadsInOneLine() {
        AddressLines lines = paulista();
        assertThat(lines.street()).isEqualTo("Avenida Paulista");
        assertThat(lines.state()).isEqualTo("SP");
        assertThat(lines.reference()).isNull();
        assertThat(lines.oneLine()).isEqualTo("Avenida Paulista, 1000, apto 31 - Bela Vista, São Paulo/SP");
        // O complemento só confunde a geocodificação.
        assertThat(lines.geocodingQuery())
                .isEqualTo("Avenida Paulista, 1000, Bela Vista, São Paulo - SP, 01310-100, Brasil");
    }

    @Test
    void theWrittenAddressNeedsTheMainParts() {
        PostalCode cep = new PostalCode("01310100");
        assertThatThrownBy(() -> new AddressLines(cep, " ", "1", null, "Centro", "São Paulo", "SP", null))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("a rua");
        assertThatThrownBy(() -> new AddressLines(cep, "Rua A", "", null, "Centro", "São Paulo", "SP", null))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("o número");
        assertThatThrownBy(() -> new AddressLines(cep, "Rua A", "1", null, "Centro", "São Paulo", "XX", null))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("Estado");
        assertThatThrownBy(() -> new AddressLines(cep, "Rua A", "12345678901", null, "Centro", "São Paulo", "SP",
                null)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void thePostalCodeKeepsOnlyTheDigits() {
        assertThat(new PostalCode("01310-100").value()).isEqualTo("01310100");
        assertThat(new PostalCode("01310100").formatted()).isEqualTo("01310-100");
        assertThatThrownBy(() -> new PostalCode("0131010")).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> new PostalCode("00000-000")).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> new PostalCode(null)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void thePinIsValidForThirtyDays() {
        CustomerAddress address = CustomerAddress.register(SAKURA, JOAO, paulista(), PIN, NOW);
        assertThat(address.pinValidAt(NOW.plus(Duration.ofDays(29)))).isTrue();
        assertThat(address.pinValidAt(NOW.plus(Duration.ofDays(30)))).isFalse();
        assertThat(address.routeDistanceMeters()).isNull();
    }

    @Test
    void anotherPinDropsTheDistance() {
        CustomerAddress measured = CustomerAddress.register(SAKURA, JOAO, paulista(), PIN, NOW).withRouteDistance(3200);
        assertThat(measured.routeDistanceMeters()).isEqualTo(3200);
        Instant later = NOW.plus(Duration.ofDays(40));
        CustomerAddress repinned = measured.repin(new GeoPoint(-23.5615, -46.6560), later);
        assertThat(repinned.routeDistanceMeters()).isNull();
        assertThat(repinned.pinValidAt(later)).isTrue();
        assertThat(repinned.lastUsedAt()).isEqualTo(later);
    }

    @Test
    void aRemovedAddressLosesThePin() {
        CustomerAddress removed = CustomerAddress.register(SAKURA, JOAO, paulista(), PIN, NOW).withRouteDistance(10)
                .remove();
        assertThat(removed.active()).isFalse();
        assertThat(removed.pin()).isNull();
        assertThat(removed.pinConfirmedAt()).isNull();
        assertThat(removed.routeDistanceMeters()).isNull();
        assertThat(removed.pinValidAt(NOW)).isFalse();
    }

    @Test
    void aPointMustBeOnTheMap() {
        assertThatThrownBy(() -> new GeoPoint(91, 0)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> new GeoPoint(0, Double.NaN)).isInstanceOf(InvalidValueException.class);
        // 0,01° de latitude são uns 1.112 m.
        assertThat(PIN.straightDistanceTo(new GeoPoint(PIN.latitude() + 0.01, PIN.longitude())))
                .isBetween(1100.0, 1125.0);
    }
}
