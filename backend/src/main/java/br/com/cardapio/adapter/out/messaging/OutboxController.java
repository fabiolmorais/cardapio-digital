package br.com.cardapio.adapter.out.messaging;

import br.com.cardapio.domain.shared.model.PhoneNumber;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * A caixa de saída local, para ler o código sem um celular de verdade: GET /api/v1/dev/outbox?phone=...
 * Só existe com a caixa de saída ligada (e ela só sobe com banco local); fora da documentação da API.
 */
@RestController
@Hidden
@ConditionalOnProperty(prefix = "app.messaging", name = "provider", havingValue = "outbox")
@RequestMapping(OutboxController.PATH)
class OutboxController {

    static final String PATH = "/api/v1/dev/outbox";

    record SentMessage(String text, Instant sentAt) {
    }

    private final OutboxMessaging outbox;

    OutboxController(OutboxMessaging outbox) {
        this.outbox = outbox;
    }

    @GetMapping
    List<SentMessage> sentTo(@RequestParam String phone) {
        return outbox.sentTo(new PhoneNumber(phone)).stream()
                .map(m -> new SentMessage(m.text(), m.sentAt()))
                .toList();
    }
}
