package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.customer.model.AddressLines;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;

import java.util.Objects;

/**
 * Um endereço salvo do cliente e se o restaurante entrega nele, com a taxa (ADR 0016, seção 4).
 *
 * @param pin            o ponto confirmado; null quando venceu (30 dias) e precisa confirmar de novo
 * @param distanceMeters a distância pela rota; null sem pino ou sem cálculo
 * @param fee            a taxa de entrega; só em {@link Status#DELIVERS}
 */
public record AddressQuote(CustomerAddressId id, AddressLines lines, GeoPoint pin, Status status,
                           Integer distanceMeters, Money fee) {

    public enum Status {
        /** Entrega, com a taxa da faixa. */
        DELIVERS,
        /** Mais longe que a última faixa. */
        OUT_OF_AREA,
        /** O pino venceu: confirmar no mapa de novo. */
        NEEDS_PIN,
        /** O serviço de rotas não achou caminho até o ponto. */
        NO_ROUTE,
        /** O serviço de rotas não respondeu agora; tentar de novo. */
        UNAVAILABLE,
        /** O restaurante não entrega (só retirada). */
        NOT_DELIVERING
    }

    public AddressQuote {
        Objects.requireNonNull(id);
        Objects.requireNonNull(lines);
        Objects.requireNonNull(status);
        if ((status == Status.DELIVERS) != (fee != null)) {
            throw new IllegalArgumentException("A taxa vem só quando entrega");
        }
    }
}
