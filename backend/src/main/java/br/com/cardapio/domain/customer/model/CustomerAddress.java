package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.GeoPoint;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Um endereço de entrega salvo pelo cliente (ADR 0016, seções 4 e 5), do restaurante como o cliente.
 *
 * <p>O pino é o ponto que o cliente confirmou no mapa. Vale por {@link #PIN_VALIDITY}: os termos do
 * Google limitam a 30 dias a guarda das coordenadas que ele devolve, e depois disso o pino e a
 * distância saem, e o próximo pedido pede para confirmar o pino de novo (uma consulta a mais, que
 * ainda confere se o endereço continua certo).
 *
 * <p>A distância pela rota é calculada uma vez por pino, e guardada (o serviço de rotas usa o mapa
 * aberto, que permite); sai quando o pino muda ou o restaurante muda o ponto de saída.
 *
 * @param pin                 o ponto confirmado; null quando venceu ou ainda não foi confirmado
 * @param routeDistanceMeters a distância pela rota desde o restaurante; null até calcular
 * @param active              false quando o cliente remove o endereço (os pedidos antigos têm a cópia)
 */
public record CustomerAddress(
        CustomerAddressId id,
        EstablishmentId establishmentId,
        CustomerId customerId,
        AddressLines lines,
        GeoPoint pin,
        Instant pinConfirmedAt,
        Integer routeDistanceMeters,
        boolean active,
        Instant createdAt,
        Instant lastUsedAt
) {

    public static final Duration PIN_VALIDITY = Duration.ofDays(30);
    /** Endereços salvos por cliente, para a lista não crescer sem fim. */
    public static final int MAX_PER_CUSTOMER = 10;

    public CustomerAddress {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(customerId);
        Objects.requireNonNull(lines);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(lastUsedAt);
        if ((pin == null) != (pinConfirmedAt == null)) {
            throw new IllegalArgumentException("O pino e a data da confirmação andam juntos");
        }
        if (pin == null) {
            routeDistanceMeters = null;
        }
        if (routeDistanceMeters != null && routeDistanceMeters < 0) {
            throw new IllegalArgumentException("Distância negativa");
        }
    }

    public static CustomerAddress register(EstablishmentId establishmentId, CustomerId customerId, AddressLines lines,
                                           GeoPoint pin, Instant now) {
        return new CustomerAddress(CustomerAddressId.newId(), establishmentId, customerId, lines,
                Objects.requireNonNull(pin), now, null, true, now, now);
    }

    /** O pino ainda vale: confirmado há menos de 30 dias. */
    public boolean pinValidAt(Instant now) {
        return pin != null && now.isBefore(pinConfirmedAt.plus(PIN_VALIDITY));
    }

    /** O cliente confirmou o pino de novo (ou arrastou): a distância é calculada outra vez. */
    public CustomerAddress repin(GeoPoint newPin, Instant now) {
        return new CustomerAddress(id, establishmentId, customerId, lines, Objects.requireNonNull(newPin), now, null,
                active, createdAt, now);
    }

    public CustomerAddress withRouteDistance(int meters) {
        return new CustomerAddress(id, establishmentId, customerId, lines, pin, pinConfirmedAt, meters, active,
                createdAt, lastUsedAt);
    }

    /** Um pedido foi para este endereço: ele sobe para o topo da lista. */
    public CustomerAddress usedAt(Instant now) {
        return new CustomerAddress(id, establishmentId, customerId, lines, pin, pinConfirmedAt, routeDistanceMeters,
                active, createdAt, now);
    }

    /** O cliente tirou o endereço da lista: sai também o pino. */
    public CustomerAddress remove() {
        return new CustomerAddress(id, establishmentId, customerId, lines, null, null, null, false, createdAt,
                lastUsedAt);
    }
}
