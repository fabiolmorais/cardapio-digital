package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.application.port.in.menu.PublicMenu;
import br.com.cardapio.domain.brand.model.BrandColor;
import br.com.cardapio.domain.brand.model.LogoVariant;
import br.com.cardapio.domain.brand.model.Theme;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.menu.model.ProductId;
import br.com.cardapio.domain.shared.model.Money;

import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

/**
 * O link do delivery do restaurante (desenho "Delivery · Cardápio"): a marca, se está aceitando pedidos
 * agora, a retirada e o cardápio.
 *
 * @param open                 aceita pedidos agora: ligado, sem pausa, dentro de um horário e com a
 *                             assinatura em dia
 * @param closesAt             até que horas aceita pedidos hoje (no relógio do restaurante); null fechado
 * @param payOnPickupKnownOnly pagar na retirada só quem já recebeu um pedido (contra trote)
 * @param menu                 o cardápio à la carte (o que é só do rodízio não entra)
 * @param onlyInHouse          os produtos do cardápio que não vão no delivery ("Só no salão")
 * @param whatsapp             o restaurante conectou o WhatsApp: dá para "Confirmar pelo WhatsApp"
 * @param delivers             o restaurante entrega, além da retirada (marcou o ponto de saída e as faixas)
 * @param minimumOrder         o valor mínimo dos itens para entregar; zero sem mínimo
 * @param payOnDelivery        as formas de pagamento aceitas na entrega
 */
public record Storefront(
        String establishmentName,
        BrandColor color,
        Theme theme,
        Map<LogoVariant, String> logoUrls,
        String instagram,
        boolean open,
        LocalTime closesAt,
        String pickupAddress,
        int prepMinutes,
        Set<PaymentMethod> payOnPickup,
        boolean payOnPickupKnownOnly,
        PublicMenu menu,
        Set<ProductId> onlyInHouse,
        boolean whatsapp,
        boolean delivers,
        Money minimumOrder,
        Set<PaymentMethod> payOnDelivery
) {

    public Storefront {
        logoUrls = Map.copyOf(logoUrls);
        payOnPickup = Set.copyOf(payOnPickup);
        onlyInHouse = Set.copyOf(onlyInHouse);
        payOnDelivery = Set.copyOf(payOnDelivery);
    }
}
