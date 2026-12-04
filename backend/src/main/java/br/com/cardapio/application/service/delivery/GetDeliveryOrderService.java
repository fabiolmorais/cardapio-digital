package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.DeliveryOrderView;
import br.com.cardapio.application.port.in.delivery.GetDeliveryOrderUseCase;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.order.OrderWithItems;
import br.com.cardapio.domain.brand.model.Brand;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderNotFoundException;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.order.model.OrderItemStatus;
import br.com.cardapio.domain.order.model.Tab;
import org.springframework.transaction.annotation.Transactional;

/**
 * A página pública do pedido (/p/{token}, desenho "Delivery · Acompanhar"): o token aleatório sozinho
 * diz o pedido e o restaurante, como o token da mesa. Não mostra o nome nem o telefone do cliente.
 */
public class GetDeliveryOrderService implements GetDeliveryOrderUseCase {

    /** O token tem 43 letras (32 bytes em Base64 sem preenchimento); fora disso, nem consulta. */
    private static final int TOKEN_MAX = 64;

    private final DeliveryOrderPort deliveryOrders;
    private final OrderPort orders;
    private final BrandPort brands;
    private final DeliverySettingsPort settings;

    public GetDeliveryOrderService(DeliveryOrderPort deliveryOrders, OrderPort orders, BrandPort brands,
                                   DeliverySettingsPort settings) {
        this.deliveryOrders = deliveryOrders;
        this.orders = orders;
        this.brands = brands;
        this.settings = settings;
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryOrderView get(String publicToken) {
        if (publicToken == null || publicToken.isBlank() || publicToken.length() > TOKEN_MAX) {
            throw new DeliveryOrderNotFoundException();
        }
        DeliveryOrder delivery = deliveryOrders.findByToken(publicToken)
                .orElseThrow(DeliveryOrderNotFoundException::new);
        var establishmentId = delivery.establishmentId();
        OrderWithItems placed = orders.findByTab(establishmentId, delivery.tabId()).stream()
                .filter(o -> o.order().id().equals(delivery.orderId()))
                .findFirst()
                .orElseThrow(DeliveryOrderNotFoundException::new);
        Brand brand = brands.find(establishmentId);
        DeliveryDestination to = delivery.destination();
        String pickupAddress = settings.find(establishmentId).map(DeliverySettings::pickupAddress).orElse(null);
        return new DeliveryOrderView(brand.name(), brand.color(), brand.theme(), placed.order().number(),
                delivery.kind(), delivery.status(), delivery.placedAt(), delivery.acceptedAt(), delivery.readyAt(),
                delivery.dispatchedAt(), delivery.finishedAt(), delivery.refusedAt(), delivery.refusalReason(), delivery.readyBy(),
                pickupAddress, to == null ? null : to.address(), to == null ? null : to.reference(),
                delivery.payment(), delivery.changeFor() == null ? null : delivery.changeFor().cents(),
                delivery.deliveryFee().cents(),
                // O total de agora: um item cancelado pelo restaurante sai da conta; a taxa continua.
                delivery.amountDue(placed.items().isEmpty() ? delivery.total() : Tab.totalOf(placed.items()))
                        .cents(),
                placed.items().stream()
                        .map(i -> new DeliveryOrderView.Item(i.quantity(), i.productName(), i.choices(), i.note(),
                                i.unitPrice().cents(), i.status() == OrderItemStatus.CANCELED))
                        .toList());
    }
}
