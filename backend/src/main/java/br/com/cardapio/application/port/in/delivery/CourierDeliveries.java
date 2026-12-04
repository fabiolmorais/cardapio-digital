package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;
import br.com.cardapio.domain.shared.model.GeoPoint;

import java.time.Instant;
import java.util.List;

/**
 * O que o entregador vê no celular, num restaurante (desenhos "Entregador · Viagem em andamento" e
 * "Entregador · Pedidos prontos"): a viagem dele na rua, se houver; senão, os pedidos prontos para levar,
 * se o restaurante deixa o entregador montar a viagem. Só as entregas dele: nunca as de outro entregador.
 *
 * @param trip        a viagem dele na rua; null se ele está no restaurante
 * @param canAssemble o restaurante deixa o entregador montar a própria viagem
 * @param ready       os pedidos de entrega prontos, do mais antigo; vazio com viagem ou sem a opção
 */
public record CourierDeliveries(Trip trip, boolean canAssemble, List<Ready> ready) {

    public CourierDeliveries {
        ready = List.copyOf(ready);
    }

    public record Trip(DeliveryTripId id, Instant dispatchedAt, List<Stop> stops) {

        public Trip {
            stops = List.copyOf(stops);
        }
    }

    /**
     * Uma parada. As que faltam vêm com o que o entregador precisa na porta; a entregue, só com a hora.
     *
     * @param customerPhone  para ligar; null na parada entregue ou com o cliente anonimizado
     * @param address        a cópia do endereço do pedido; null na parada entregue
     * @param point          o pino, para abrir no mapa; null na parada entregue ou depois de 30 dias
     * @param totalCents     o que cobrar: os itens de agora mais a taxa
     */
    public record Stop(DeliveryOrderId id, int number, String customerName, DeliveryStatus status, Instant finishedAt,
                       String customerPhone, String address, String reference, GeoPoint point,
                       PaymentMethod payment, Long changeForCents, long totalCents) {
    }

    /** Um pedido pronto para levar: o número, o cliente, para onde e desde quando espera. */
    public record Ready(DeliveryOrderId id, int number, String customerName, String address, int distanceMeters,
                        Instant readyAt) {
    }
}
