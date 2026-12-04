package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.GetStorefrontUseCase;
import br.com.cardapio.application.port.in.delivery.Storefront;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.billing.DeliveryBillingPort;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import br.com.cardapio.application.port.out.media.MediaStoragePort;
import br.com.cardapio.application.port.out.menu.ProductPort;
import br.com.cardapio.application.port.out.plan.SubscriptionPort;
import br.com.cardapio.application.service.menu.PublicMenuBuilder;
import br.com.cardapio.application.service.plan.PlanAllowances;
import br.com.cardapio.domain.brand.model.Brand;
import br.com.cardapio.domain.brand.model.LogoVariant;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.delivery.model.DeliveryHours;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.menu.model.Product;
import br.com.cardapio.domain.menu.model.ProductId;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O link do delivery (desenho "Delivery · Cardápio"): a marca, se aceita pedidos agora e o cardápio
 * à la carte. O que é só do rodízio não aparece; o que não vai no delivery aparece como "Só no salão".
 */
public class GetStorefrontService implements GetStorefrontUseCase {

    private final StorefrontPort storefronts;
    private final DeliverySettingsPort settings;
    private final BrandPort brands;
    private final MediaStoragePort storage;
    private final EstablishmentTimeZonePort timeZones;
    private final SubscriptionPort subscriptions;
    private final ProductPort products;
    private final PublicMenuBuilder menus;
    private final WhatsAppAccountPort whatsapp;
    private final DeliveryAreaPort areas;
    private final DeliveryBillingPort billing;
    private final Clock clock;

    public GetStorefrontService(StorefrontPort storefronts, DeliverySettingsPort settings, BrandPort brands,
                                MediaStoragePort storage, EstablishmentTimeZonePort timeZones,
                                SubscriptionPort subscriptions, ProductPort products, PublicMenuBuilder menus,
                                WhatsAppAccountPort whatsapp, DeliveryAreaPort areas, DeliveryBillingPort billing,
                                Clock clock) {
        this.storefronts = storefronts;
        this.settings = settings;
        this.brands = brands;
        this.storage = storage;
        this.timeZones = timeZones;
        this.subscriptions = subscriptions;
        this.products = products;
        this.menus = menus;
        this.whatsapp = whatsapp;
        this.areas = areas;
        this.billing = billing;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Storefront get(String slug) {
        Instant now = clock.instant();
        Storefronts.Resolved found = Storefronts.resolve(storefronts, settings, slug);
        var establishmentId = found.establishmentId();
        DeliverySettings rules = found.settings();
        LocalDateTime local = LocalDateTime.ofInstant(now, timeZones.timeZoneOf(establishmentId));
        // Fatura do delivery vencida (ADR 0017): o link fica fechado até o pagamento.
        boolean open = rules.acceptsOrdersAt(local) && PlanAllowances.serving(subscriptions, establishmentId, now)
                && !billing.hasOverdueInvoice(establishmentId, local.toLocalDate());
        LocalTime closesAt = open
                ? rules.hours().stream().filter(h -> h.contains(local)).map(DeliveryHours::closes).findFirst()
                        .orElse(null)
                : null;

        List<Product> aLaCarte = products.findAllActive(establishmentId).stream()
                .filter(p -> p.details().aLaCarte())
                .toList();
        Set<ProductId> onlyInHouse = aLaCarte.stream()
                .filter(p -> !p.details().availableForDelivery())
                .map(Product::id)
                .collect(Collectors.toSet());

        DeliveryArea area = areas.find(establishmentId)
                .orElseGet(() -> DeliveryArea.defaults(establishmentId, now));
        Brand brand = brands.find(establishmentId);
        Map<LogoVariant, String> logo = brand.hasLogo()
                ? Arrays.stream(LogoVariant.values())
                        .collect(Collectors.toMap(Function.identity(), v -> storage.publicUrl(brand.logoFile(v))))
                : Map.of();
        return new Storefront(brand.name(), brand.color(), brand.theme(), logo,
                brand.instagram() == null ? null : brand.instagram().value(), open, closesAt,
                rules.pickupAddress(), rules.prepMinutes(), rules.payOnPickup(), rules.payOnPickupKnownOnly(),
                menus.build(establishmentId, aLaCarte), onlyInHouse,
                whatsapp.find(establishmentId).filter(WhatsAppAccount::isConnected).isPresent(),
                area.delivers(), area.minimumOrder(), area.delivers() ? area.payOnDelivery() : Set.of());
    }
}
