package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.domain.shared.model.GeoPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Um ponto no mapa, na ida e na volta. */
@Schema(name = "GeoPoint")
record GeoPointBody(
        @Schema(requiredMode = REQUIRED, example = "-23.5505") @NotNull @DecimalMin("-90") @DecimalMax("90")
        Double latitude,
        @Schema(requiredMode = REQUIRED, example = "-46.6333") @NotNull @DecimalMin("-180") @DecimalMax("180")
        Double longitude
) {

    GeoPoint toPoint() {
        return new GeoPoint(latitude, longitude);
    }

    static GeoPointBody from(GeoPoint point) {
        return point == null ? null : new GeoPointBody(point.latitude(), point.longitude());
    }
}
