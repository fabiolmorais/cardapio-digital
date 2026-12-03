package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.whatsapp.ManageWhatsAppUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** O WhatsApp do restaurante na gestão (desenho "Gestão · Delivery e WhatsApp"): só o dono e o gerente. */
@RestController
@RequestMapping("/api/v1/whatsapp")
@PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
@Tag(name = "Delivery", description = "Delivery e retirada")
@SecurityRequirement(name = "bearer")
class WhatsAppController {

    private final ManageWhatsAppUseCase manage;

    WhatsAppController(ManageWhatsAppUseCase manage) {
        this.manage = manage;
    }

    @GetMapping
    @Operation(operationId = "getWhatsApp", summary = "O número conectado, a resposta automática e o link para divulgar")
    @ApiResponse(responseCode = "200", description = "O WhatsApp do restaurante")
    WhatsAppResponse get(@AuthenticationPrincipal Jwt jwt) {
        return WhatsAppResponse.from(manage.get(AuthenticatedUser.from(jwt).establishmentId()));
    }

    @PutMapping("/auto-reply")
    @Operation(operationId = "updateWhatsAppAutoReply", summary = "Liga, desliga ou muda o texto da resposta automática")
    @ApiResponse(responseCode = "200", description = "Salva")
    @ApiResponse(responseCode = "400", description = "Texto longo demais")
    WhatsAppResponse updateAutoReply(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody WhatsAppRequests.AutoReply body) {
        return WhatsAppResponse.from(manage.updateAutoReply(AuthenticatedUser.from(jwt).establishmentId(),
                body.autoReply(), body.replyText()));
    }
}
