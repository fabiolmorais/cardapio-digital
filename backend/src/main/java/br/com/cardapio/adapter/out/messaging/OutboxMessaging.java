package br.com.cardapio.adapter.out.messaging;

import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * A caixa de saída local (app.messaging.provider=outbox): as mensagens ficam na memória, e o
 * desenvolvedor (ou o teste) lê o código pelo OutboxController, em vez de receber no celular. Manda
 * mesmo sem o WhatsApp do restaurante conectado, para testar o código sem a Meta.
 *
 * <p>Como os códigos ficam legíveis por uma rota aberta, a aplicação só sobe com a caixa de saída e um
 * banco local (a mesma trava do BCrypt barato): ligada por engano em produção, a subida para, em vez
 * de expor os códigos. Nada vai para os logs (o telefone e o código são dados sensíveis).
 */
@Component
@ConditionalOnProperty(prefix = "app.messaging", name = "provider", havingValue = "outbox")
class OutboxMessaging implements MessagingPort {

    /** As mais recentes ficam; as antigas saem (é só para testar). */
    static final int CAPACITY = 200;
    private static final Set<String> LOCAL_DATABASE_HOSTS = Set.of("localhost", "127.0.0.1", "postgres");

    record Message(EstablishmentId establishmentId, String to, String text, Instant sentAt) {
    }

    private final Deque<Message> messages = new ArrayDeque<>();
    private final Clock clock;

    OutboxMessaging(ObjectProvider<JdbcConnectionDetails> database, Clock clock) {
        JdbcConnectionDetails details = database.getIfAvailable();
        if (!isLocalDatabase(details == null ? null : details.getJdbcUrl())) {
            throw new IllegalStateException("app.messaging.provider=outbox só vale com um banco local");
        }
        this.clock = clock;
    }

    @Override
    public synchronized void send(EstablishmentId establishmentId, String phoneNumberId, PhoneNumber to,
                                  String text) {
        if (messages.size() == CAPACITY) {
            messages.removeFirst();
        }
        messages.addLast(new Message(establishmentId, to.value(), text, clock.instant()));
    }

    /** As mensagens para este celular, da mais nova para a mais antiga. */
    synchronized List<Message> sentTo(PhoneNumber to) {
        return messages.reversed().stream().filter(m -> m.to().equals(to.value())).toList();
    }

    static boolean isLocalDatabase(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:")) {
            return false;
        }
        String host = URI.create(jdbcUrl.substring("jdbc:".length())).getHost();
        return host != null && LOCAL_DATABASE_HOSTS.contains(host);
    }
}
