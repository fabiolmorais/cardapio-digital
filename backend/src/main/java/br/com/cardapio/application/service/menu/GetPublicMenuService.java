package br.com.cardapio.application.service.menu;

import br.com.cardapio.application.port.in.menu.GetPublicMenuUseCase;
import br.com.cardapio.application.port.in.menu.PublicMenu;
import br.com.cardapio.application.port.out.floor.DiningTablePort;
import br.com.cardapio.application.port.out.menu.ProductPort;
import br.com.cardapio.application.service.floor.PublicTableLookup;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.menu.model.Product;
import br.com.cardapio.domain.menu.model.ProductOptions;
import org.springframework.transaction.annotation.Transactional;

/** O cardápio da página da mesa: todos os produtos ativos (o que é só do rodízio vai para a aba Rodízio). */
public class GetPublicMenuService implements GetPublicMenuUseCase {

    private final DiningTablePort tables;
    private final ProductPort products;
    private final PublicMenuBuilder builder;

    public GetPublicMenuService(DiningTablePort tables, ProductPort products, PublicMenuBuilder builder) {
        this.tables = tables;
        this.products = products;
        this.builder = builder;
    }

    @Override
    @Transactional(readOnly = true)
    public PublicMenu get(String tableToken) {
        EstablishmentId establishmentId = PublicTableLookup.resolve(tables, tableToken).table().establishmentId();
        return builder.build(establishmentId, products.findAllActive(establishmentId));
    }

    /** O "a partir de"; ver {@link PublicMenuBuilder#fromPrice}. */
    static Long fromPrice(Product product, ProductOptions choices) {
        return PublicMenuBuilder.fromPrice(product, choices);
    }
}
