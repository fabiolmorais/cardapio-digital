package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.AddressQuote;
import br.com.cardapio.application.port.in.delivery.CustomerAddressesUseCase;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.application.port.out.geo.PostalCodePort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.AddressNotLocatedException;
import br.com.cardapio.domain.customer.exception.CustomerAddressNotFoundException;
import br.com.cardapio.domain.customer.exception.CustomerNotIdentifiedException;
import br.com.cardapio.domain.customer.exception.PostalCodeNotFoundException;
import br.com.cardapio.domain.customer.exception.TooManyAddressesException;
import br.com.cardapio.domain.customer.model.AddressLines;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

public class CustomerAddressesService implements CustomerAddressesUseCase {

    private final StorefrontPort storefronts;
    private final DeliverySettingsPort settings;
    private final DeliveryAreaPort areas;
    private final CustomerSessionPort sessions;
    private final CustomerPort customers;
    private final CustomerAddressPort addresses;
    private final PostalCodePort postalCodes;
    private final GeocodingPort geocoding;
    private final RoutingPort routing;
    private final Clock clock;

    public CustomerAddressesService(StorefrontPort storefronts, DeliverySettingsPort settings, DeliveryAreaPort areas,
                                    CustomerSessionPort sessions, CustomerPort customers,
                                    CustomerAddressPort addresses, PostalCodePort postalCodes,
                                    GeocodingPort geocoding, RoutingPort routing, Clock clock) {
        this.storefronts = storefronts;
        this.settings = settings;
        this.areas = areas;
        this.sessions = sessions;
        this.customers = customers;
        this.addresses = addresses;
        this.postalCodes = postalCodes;
        this.geocoding = geocoding;
        this.routing = routing;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PostalAddress lookUpPostalCode(String slug, String postalCode) {
        Storefronts.resolve(storefronts, settings, slug);
        return postalCodes.find(new PostalCode(postalCode)).orElseThrow(PostalCodeNotFoundException::new);
    }

    @Override
    @Transactional
    public List<AddressQuote> list(String slug, String sessionToken) {
        Instant now = clock.instant();
        Context context = context(slug, sessionToken, now);
        return addresses.findActive(context.establishmentId(), context.customer().id()).stream()
                .map(a -> AddressQuotes.quote(a, context.area(), routing, addresses, now))
                .toList();
    }

    /** Uma consulta paga ao Google: só com o celular identificado, e com o limite de tentativas da rota. */
    @Override
    @Transactional(readOnly = true)
    public GeoPoint locate(String slug, String sessionToken, AddressLines lines) {
        context(slug, sessionToken, clock.instant());
        return geocoding.locate(lines.geocodingQuery()).orElseThrow(AddressNotLocatedException::new);
    }

    @Override
    @Transactional
    public AddressQuote add(String slug, String sessionToken, AddressLines lines, GeoPoint pin) {
        Instant now = clock.instant();
        Context context = context(slug, sessionToken, now);
        if (addresses.findActive(context.establishmentId(), context.customer().id()).size()
                >= CustomerAddress.MAX_PER_CUSTOMER) {
            throw new TooManyAddressesException();
        }
        CustomerAddress address = CustomerAddress.register(context.establishmentId(), context.customer().id(), lines,
                pin, now);
        addresses.save(address);
        return AddressQuotes.quote(address, context.area(), routing, addresses, now);
    }

    @Override
    @Transactional
    public AddressQuote repin(String slug, String sessionToken, CustomerAddressId id, GeoPoint pin) {
        Instant now = clock.instant();
        Context context = context(slug, sessionToken, now);
        CustomerAddress repinned = addresses.find(context.establishmentId(), context.customer().id(), id)
                .orElseThrow(CustomerAddressNotFoundException::new)
                .repin(pin, now);
        addresses.save(repinned);
        return AddressQuotes.quote(repinned, context.area(), routing, addresses, now);
    }

    @Override
    @Transactional
    public void remove(String slug, String sessionToken, CustomerAddressId id) {
        Context context = context(slug, sessionToken, clock.instant());
        addresses.save(addresses.find(context.establishmentId(), context.customer().id(), id)
                .orElseThrow(CustomerAddressNotFoundException::new)
                .remove());
    }

    private record Context(EstablishmentId establishmentId, Customer customer, DeliveryArea area) {
    }

    private Context context(String slug, String sessionToken, Instant now) {
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, slug).establishmentId();
        Customer customer = Customers.current(sessions, customers, establishmentId, sessionToken, now)
                .orElseThrow(CustomerNotIdentifiedException::new);
        DeliveryArea area = areas.find(establishmentId).orElseGet(() -> DeliveryArea.defaults(establishmentId, now));
        return new Context(establishmentId, customer, area);
    }
}
