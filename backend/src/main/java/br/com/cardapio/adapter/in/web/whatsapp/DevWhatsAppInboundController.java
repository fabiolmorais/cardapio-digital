package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.application.port.in.whatsapp.InboundWhatsAppMessage;
import br.com.cardapio.application.port.in.whatsapp.ReceiveWhatsAppUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

/**
 * Uma mensagem de cliente de mentira, como se viesse pelo aviso da Meta: o e2e testa a resposta
 * automática e o "Confirmar pelo WhatsApp" sem a Meta. Só existe com a caixa de saída local
 * (app.messaging.provider=outbox), que só sobe com banco local. Fora da documentação.
 */
@RestController
@Hidden
@ConditionalOnProperty(prefix = "app.messaging", name = "provider", havingValue = "outbox")
class DevWhatsAppInboundController {

    private final ReceiveWhatsAppUseCase receive;
    private final Clock clock;

    DevWhatsAppInboundController(ReceiveWhatsAppUseCase receive, Clock clock) {
        this.receive = receive;
        this.clock = clock;
    }

    @PostMapping("/api/v1/dev/whatsapp/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void receive(@Valid @RequestBody WhatsAppRequests.Inbound body) {
        receive.received(new InboundWhatsAppMessage(body.phoneNumberId(), body.from(), body.name(), body.text(),
                clock.instant()));
    }
}
