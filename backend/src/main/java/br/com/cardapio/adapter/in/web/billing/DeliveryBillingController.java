package br.com.cardapio.adapter.in.web.billing;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.adapter.in.web.shared.PageResponse;
import br.com.cardapio.application.port.in.billing.ChangeBillingDayUseCase;
import br.com.cardapio.application.port.in.billing.GetDeliveryBillingUseCase;
import br.com.cardapio.application.port.shared.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** A cobrança do delivery na tela Assinatura (ADR 0017): a estimativa, o dia do fechamento e as faturas. */
@RestController
@Validated
@RequestMapping("/api/v1/subscription/delivery")
@Tag(name = "Assinatura", description = "O plano do restaurante, o teste grátis e os limites")
@SecurityRequirement(name = "bearer")
@PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
class DeliveryBillingController {

    private final GetDeliveryBillingUseCase billing;
    private final ChangeBillingDayUseCase changeDay;

    DeliveryBillingController(GetDeliveryBillingUseCase billing, ChangeBillingDayUseCase changeDay) {
        this.billing = billing;
        this.changeDay = changeDay;
    }

    @GetMapping
    @Operation(operationId = "getDeliveryBilling", summary = "A cobrança do delivery: o período aberto e a estimativa")
    @ApiResponse(responseCode = "200", description = "A cobrança do delivery")
    DeliveryBillingResponse get(@AuthenticationPrincipal Jwt jwt) {
        return DeliveryBillingResponse.from(billing.get(AuthenticatedUser.from(jwt).establishmentId()));
    }

    /** O dia do fechamento é decisão de quem paga: só o dono. */
    @PutMapping("/billing-day")
    @PreAuthorize("hasRole('OWNER')")
    @Operation(operationId = "changeDeliveryBillingDay",
            summary = "Escolhe o dia do fechamento (vale a partir do próximo fechamento)")
    @ApiResponse(responseCode = "200", description = "A cobrança do delivery, com o dia escolhido")
    @ApiResponse(responseCode = "400", description = "Dia fora de 1 a 28",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    DeliveryBillingResponse changeDay(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BillingDayRequest request) {
        return DeliveryBillingResponse.from(
                changeDay.change(AuthenticatedUser.from(jwt).establishmentId(), request.day()));
    }

    @GetMapping("/invoices")
    @Operation(operationId = "listDeliveryInvoices", summary = "As faturas fechadas do delivery, da mais recente")
    @ApiResponse(responseCode = "200", description = "Página de faturas")
    @ApiResponse(responseCode = "400", description = "Parâmetros de paginação inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PageResponse<DeliveryBillingResponse.Invoice> invoices(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Número da página, começando em 0")
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "Itens por página (1 a 100)")
            @RequestParam(defaultValue = "12") @Min(1) @Max(PageQuery.MAX_SIZE) int size) {
        return PageResponse.from(billing.invoices(AuthenticatedUser.from(jwt).establishmentId(),
                new PageQuery(page, size)), DeliveryBillingResponse.Invoice::from);
    }

    @Schema(name = "BillingDayRequest", description = "O dia do fechamento da fatura do delivery")
    record BillingDayRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "28", example = "5")
            @Min(1) @Max(28) int day) {
    }
}
