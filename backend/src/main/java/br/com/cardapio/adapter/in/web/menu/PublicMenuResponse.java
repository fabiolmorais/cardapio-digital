package br.com.cardapio.adapter.in.web.menu;

import br.com.cardapio.domain.menu.model.ProductId;
import br.com.cardapio.application.port.in.menu.PublicMenu;
import br.com.cardapio.domain.menu.model.ImageVariant;
import br.com.cardapio.domain.menu.model.MediaType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * O cardápio da página da mesa, inteiro, como UM documento (ADR 0006): não é uma lista
 * paginada, e o teto de 500 produtos (Product.MAX_PER_ESTABLISHMENT) mantém o tamanho sob controle.
 */
@Schema(name = "PublicMenu")
public record PublicMenuResponse(
        @Schema(requiredMode = REQUIRED) List<Category> categories,
        @Schema(requiredMode = REQUIRED, description = "Os mais pedidos dos últimos 30 dias (ids, do mais pedido); "
                + "vazio enquanto houver menos de 3") List<UUID> mostOrdered,
        @Schema(requiredMode = REQUIRED, description = "Os grupos de opções usados no cardápio, uma vez cada "
                + "(os produtos apontam para eles pelo id)") List<OptionDtos.Group> optionGroups,
        @Schema(requiredMode = REQUIRED, description = "A galeria de cada opção com foto ou vídeo (o sabor da "
                + "pizza); a opção sem mídia não aparece") List<OptionGallery> optionMedia) {

    @Schema(name = "PublicOptionGallery", description = "As fotos e os vídeos de uma opção, em ordem (a primeira "
            + "foto é a capa)")
    record OptionGallery(
            @Schema(requiredMode = REQUIRED) UUID optionId,
            @Schema(requiredMode = REQUIRED) List<Media> media
    ) {
    }

    @Schema(name = "PublicMenuCategory")
    record Category(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED, example = "Entradas") String name,
            @Schema(requiredMode = REQUIRED) List<Item> products
    ) {
    }

    @Schema(name = "PublicMenuItem", description = "Preços em centavos")
    record Item(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED) String name,
            @Schema(requiredMode = REQUIRED, description = "Vazia quando o restaurante não escreveu") String description,
            @Schema(requiredMode = REQUIRED, example = "1990") long priceCents,
            @Schema(description = "null quando não há promoção", example = "1590") Long promoPriceCents,
            @Schema(requiredMode = REQUIRED) boolean featured,
            @Schema(requiredMode = REQUIRED, description = "false: \"Esgotado hoje\" (aparece, mas não pode ser pedido)") boolean available,
            @Schema(requiredMode = REQUIRED, description = "false: só do rodízio (só na aba Rodízio, sem preço)")
            boolean aLaCarte,
            @Schema(description = "Quantas pessoas o prato serve; null quando não informado", example = "2")
            Integer serves,
            @Schema(description = "A capa (a primeira foto); null quando o produto não tem foto") Photo photo,
            @Schema(requiredMode = REQUIRED, description = "A galeria pronta, em ordem: fotos e vídeos (o Reels)")
            List<Media> media,
            @Schema(description = "O \"a partir de\" quando o preço depende do tamanho ou de uma opção obrigatória; "
                    + "null no produto de sempre", example = "4990") Long fromPriceCents,
            @Schema(requiredMode = REQUIRED, description = "Os tamanhos; vazio sem tamanhos")
            List<OptionDtos.Variant> variants,
            @Schema(requiredMode = REQUIRED, description = "Os grupos de opções, na ordem em que o cliente vê")
            List<GroupLink> optionGroups,
            @Schema(requiredMode = REQUIRED, description = "Preços de opções num tamanho (quando mudam)")
            List<OptionDtos.Price> optionPrices
    ) {
    }

    @Schema(name = "PublicMenuGroupLink", description = "Um grupo de opções de um produto")
    record GroupLink(
            @Schema(requiredMode = REQUIRED, description = "O id em optionGroups") UUID groupId,
            @Schema(requiredMode = REQUIRED, description = "Mínimo e máximo em cada tamanho (quando mudam)")
            List<OptionDtos.Limit> limits
    ) {
    }

    @Schema(name = "PublicMenuMedia", description = "Uma foto (image) ou um vídeo (video) da galeria do prato")
    record Media(
            @Schema(requiredMode = REQUIRED) MediaType type,
            @Schema(requiredMode = REQUIRED, description = "Largura, para a tela reservar o espaço") int width,
            @Schema(requiredMode = REQUIRED) int height,
            @Schema(description = "Os tamanhos da foto; null no vídeo") Photo image,
            @Schema(description = "O vídeo; null na foto") Video video
    ) {
    }

    @Schema(name = "PublicMenuVideo")
    record Video(
            @Schema(requiredMode = REQUIRED, description = "O MP4 para tocar") String url,
            @Schema(description = "A capa do vídeo, se o serviço gera uma") String poster,
            @Schema(requiredMode = REQUIRED) int durationSeconds
    ) {
    }

    @Schema(name = "PublicMenuPhoto")
    record Photo(
            @Schema(requiredMode = REQUIRED, description = "Quadrada, 240 px") String thumb,
            @Schema(requiredMode = REQUIRED, description = "Até 720 px") String medium,
            @Schema(requiredMode = REQUIRED, description = "Até 1440 px") String large
    ) {
    }

    public static PublicMenuResponse from(PublicMenu menu) {
        // Cada grupo uma vez só, na ordem em que aparece no cardápio.
        Map<UUID, OptionDtos.Group> groups = new LinkedHashMap<>();
        menu.categories().forEach(c -> c.products().forEach(p -> p.options().groups().forEach(g ->
                groups.putIfAbsent(g.group().id().value(), OptionDtos.Group.from(g.group(), g.items(), null)))));
        return new PublicMenuResponse(menu.categories().stream()
                .map(c -> new Category(c.id().value(), c.name(), c.products().stream()
                        .map(p -> new Item(p.id().value(), p.name(), p.description(), p.priceCents(),
                                p.promoPriceCents(), p.featured(), p.available(), p.aLaCarte(), p.serves(), photo(p.photoUrls()),
                                p.media().stream().map(PublicMenuResponse::media).toList(), p.fromPriceCents(),
                                p.options().variants().stream().map(OptionDtos.Variant::from).toList(),
                                p.options().groups().stream().map(g -> new GroupLink(g.group().id().value(),
                                        OptionDtos.Limit.from(g.limits()))).toList(),
                                OptionDtos.Price.from(p.options())))
                        .toList()))
                .toList(), menu.mostOrdered().stream().map(ProductId::value).toList(), List.copyOf(groups.values()),
                menu.optionMedia().entrySet().stream().map(e -> new OptionGallery(e.getKey().value(),
                        e.getValue().stream().map(PublicMenuResponse::media).toList())).toList());
    }

    private static Media media(PublicMenu.Media m) {
        return new Media(m.type(), m.width(), m.height(), photo(m.imageUrls()),
                m.videoUrl() == null ? null : new Video(m.videoUrl(), m.posterUrl(), m.durationSeconds()));
    }

    private static Photo photo(Map<ImageVariant, String> urls) {
        return urls.isEmpty() ? null : new Photo(urls.get(ImageVariant.THUMB), urls.get(ImageVariant.MEDIUM),
                urls.get(ImageVariant.LARGE));
    }
}
