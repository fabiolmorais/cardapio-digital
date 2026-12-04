package br.com.cardapio.adapter.in.web.account;

import br.com.cardapio.application.port.in.account.EstablishmentAccess;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Estabelecimento em que a pessoa está trabalhando, com o papel dela ali. */
@Schema(name = "EstablishmentAccess")
record EstablishmentAccessResponse(
        @Schema(requiredMode = REQUIRED) UUID id,
        @Schema(requiredMode = REQUIRED, example = "Sakura Sushi") String name,
        @Schema(requiredMode = REQUIRED, example = "sakura-sushi") String slug,
        @Schema(requiredMode = REQUIRED, description = "O fuso do restaurante: os dias (\"hoje\", \"ontem\") são os dele",
                example = "America/Sao_Paulo") String timeZone,
        @Schema(requiredMode = REQUIRED) RoleDto role
) {

    enum RoleDto { OWNER, MANAGER, STAFF, KITCHEN, COURIER }

    static EstablishmentAccessResponse from(EstablishmentAccess a) {
        return new EstablishmentAccessResponse(a.establishmentId().value(), a.name(), a.slug(), a.timeZone(),
                RoleDto.valueOf(a.role().name()));
    }
}
