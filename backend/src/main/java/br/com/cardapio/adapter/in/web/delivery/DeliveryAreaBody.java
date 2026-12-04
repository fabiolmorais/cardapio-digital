package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.delivery.model.DeliveryFeeBand;
import br.com.cardapio.domain.shared.model.Money;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** A entrega (ADR 0016, seção 4): o ponto de saída e as faixas de taxa, na ida e na volta. */
@Schema(name = "DeliveryArea")
record DeliveryAreaBody(
        @Schema(requiredMode = REQUIRED, description = "O restaurante entrega, além da retirada")
        boolean delivers,
        @Schema(description = "De onde o motoboy sai, confirmado no mapa; obrigatório para entregar")
        @Valid GeoPointBody origin,
        @Schema(requiredMode = REQUIRED, description = "As faixas pela distância da rota; fora da última, não entrega")
        @NotNull @Size(max = DeliveryArea.MAX_BANDS) List<@Valid @NotNull Band> bands
) {

    @Schema(name = "DeliveryFeeBand")
    record Band(
            @Schema(requiredMode = REQUIRED, description = "Até quantos metros pela rota", example = "3000")
            @Min(DeliveryFeeBand.MIN_METERS) @Max(DeliveryFeeBand.MAX_METERS) int upToMeters,
            @Schema(requiredMode = REQUIRED, description = "A taxa, em centavos (0 é grátis)", example = "700")
            @Min(0) @Max(20_000) long feeCents
    ) {
    }

    List<DeliveryFeeBand> toBands() {
        return bands.stream().map(b -> new DeliveryFeeBand(b.upToMeters(), Money.ofCents(b.feeCents()))).toList();
    }

    static DeliveryAreaBody from(DeliveryArea area) {
        return new DeliveryAreaBody(area.delivers(), GeoPointBody.from(area.origin()),
                area.bands().stream().map(b -> new Band(b.upToMeters(), b.fee().cents())).toList());
    }
}
