package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.NotifyDeliveryCustomerUseCase;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConversationPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.MessagingUnavailableException;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.delivery.event.DeliveryOrderChanged;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.order.model.Order;
import br.com.cardapio.domain.shared.event.DomainEvent;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Os avisos do pedido pelo WhatsApp do restaurante (ADR 0016, seção 11; desenho "Delivery · WhatsApp
 * do restaurante"): aceito, com a hora de ficar pronto e o link da página; pronto para retirar; e
 * recusado, com o motivo. O resto aparece na página do pedido, que não custa nada.
 *
 * <p>Só dentro da janela de 24 horas (o cliente escreveu ao restaurante: pelo link do WhatsApp ou pelo
 * "Confirmar pelo WhatsApp"), em que a mensagem livre não tem modelo nem aprovação. Fora dela, o
 * "recusado" sairia como modelo pago, que depende da aprovação da Meta: fica para a publicação.
 */
public class NotifyDeliveryCustomerService implements NotifyDeliveryCustomerUseCase {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private final DeliveryOrderPort deliveryOrders;
    private final OrderPort orders;
    private final CustomerPort customers;
    private final WhatsAppAccountPort accounts;
    private final WhatsAppConversationPort conversations;
    private final BrandPort brands;
    private final EstablishmentTimeZonePort timeZones;
    private final MessagingPort messaging;
    private final Clock clock;
    private final String publicUrl;

    public NotifyDeliveryCustomerService(DeliveryOrderPort deliveryOrders, OrderPort orders, CustomerPort customers,
                                         WhatsAppAccountPort accounts, WhatsAppConversationPort conversations,
                                         BrandPort brands, EstablishmentTimeZonePort timeZones,
                                         MessagingPort messaging, Clock clock, String publicUrl) {
        this.deliveryOrders = deliveryOrders;
        this.orders = orders;
        this.customers = customers;
        this.accounts = accounts;
        this.conversations = conversations;
        this.brands = brands;
        this.timeZones = timeZones;
        this.messaging = messaging;
        this.clock = clock;
        this.publicUrl = publicUrl;
    }

    @Override
    @Transactional(readOnly = true)
    public void notify(DomainEvent event) {
        if (!(event instanceof DeliveryOrderChanged changed)) {
            return;
        }
        EstablishmentId establishmentId = changed.establishmentId();
        Optional<WhatsAppAccount> account = accounts.find(establishmentId).filter(WhatsAppAccount::isConnected);
        Optional<DeliveryOrder> found = deliveryOrders.findById(establishmentId, changed.deliveryOrderId());
        if (account.isEmpty() || found.isEmpty()) {
            return;
        }
        DeliveryOrder delivery = found.get();
        // O evento pode chegar depois de outra mudança: avisa do que o pedido é agora, uma vez por passo.
        if (delivery.status() != changed.status()) {
            return;
        }
        Optional<Customer> customer = customers.findById(establishmentId, delivery.customerId());
        Optional<Order> order = orders.findOrder(establishmentId, delivery.orderId());
        if (customer.isEmpty() || order.isEmpty()) {
            return;
        }
        boolean windowOpen = conversations.find(establishmentId, customer.get().phone())
                .filter(c -> c.isWindowOpenAt(clock.instant()))
                .isPresent();
        if (!windowOpen) {
            return;
        }
        String text = text(delivery, order.get().number(), brands.find(establishmentId).name());
        if (text == null) {
            return;
        }
        try {
            messaging.send(establishmentId, account.get().phoneNumberId(), customer.get().phone(), text);
        } catch (MessagingUnavailableException e) {
            // O aviso é um extra: o cliente vê tudo na página do pedido.
        }
    }

    private String text(DeliveryOrder delivery, int number, String restaurant) {
        boolean pickup = delivery.kind() == DeliveryKind.PICKUP;
        return switch (delivery.status()) {
            case ACCEPTED -> restaurant + ": recebemos o seu pedido nº " + number + (pickup
                    ? ", para retirar. Fica pronto por volta das "
                    : ", para entregar. Sai para a entrega por volta das ")
                    + HOUR.format(delivery.readyBy().atZone(timeZones.timeZoneOf(delivery.establishmentId())))
                    + ". Acompanhe: " + publicUrl + "/p/" + delivery.publicToken();
            // Na entrega, o aviso seguinte é o "saiu para entrega": o cliente não vem buscar.
            case READY -> pickup ? restaurant + ": o seu pedido nº " + number + " está pronto. Pode vir buscar!" : null;
            case OUT_FOR_DELIVERY -> restaurant + ": o seu pedido nº " + number + " saiu para a entrega e chega já já. "
                    + "Acompanhe: " + publicUrl + "/p/" + delivery.publicToken();
            case DELIVERED -> restaurant + ": pedido nº " + number + " entregue. Bom apetite!";
            case REFUSED -> restaurant + ": não conseguimos aceitar o seu pedido nº " + number + ". Motivo: "
                    + delivery.refusalReason();
            default -> null;
        };
    }
}
