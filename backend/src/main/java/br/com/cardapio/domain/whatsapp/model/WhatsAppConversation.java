package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A conversa do restaurante com um celular, só com os horários (ADR 0016, seção 11): quando o cliente
 * escreveu, quando a resposta automática saiu e quando a equipe respondeu pelo app.
 *
 * <ul>
 *   <li>a mensagem do cliente abre a <b>janela de 24 horas</b>, em que os avisos do pedido saem como
 *       mensagens livres;</li>
 *   <li>a resposta automática sai uma vez a cada 12 horas (o link vale esse tempo) e fica quieta se um
 *       atendente respondeu nas últimas 12 horas.</li>
 * </ul>
 */
public record WhatsAppConversation(
        WhatsAppConversationId id,
        EstablishmentId establishmentId,
        PhoneNumber phone,
        Instant lastInboundAt,
        Instant lastAutoReplyAt,
        Instant lastStaffReplyAt
) {

    public static final Duration WINDOW = Duration.ofHours(24);
    public static final Duration QUIET = Duration.ofHours(12);

    public WhatsAppConversation {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(phone);
    }

    public static WhatsAppConversation start(EstablishmentId establishmentId, PhoneNumber phone) {
        return new WhatsAppConversation(WhatsAppConversationId.newId(), establishmentId, phone, null, null, null);
    }

    public WhatsAppConversation received(Instant at) {
        return new WhatsAppConversation(id, establishmentId, phone, latest(lastInboundAt, at), lastAutoReplyAt,
                lastStaffReplyAt);
    }

    public WhatsAppConversation autoReplied(Instant at) {
        return new WhatsAppConversation(id, establishmentId, phone, lastInboundAt, at, lastStaffReplyAt);
    }

    public WhatsAppConversation staffReplied(Instant at) {
        return new WhatsAppConversation(id, establishmentId, phone, lastInboundAt, lastAutoReplyAt,
                latest(lastStaffReplyAt, at));
    }

    /** O cliente escreveu nas últimas 24 horas: dá para mandar mensagem livre. */
    public boolean isWindowOpenAt(Instant now) {
        return lastInboundAt != null && now.isBefore(lastInboundAt.plus(WINDOW));
    }

    /** Nem resposta automática nem atendente nas últimas 12 horas. */
    public boolean shouldAutoReplyAt(Instant now) {
        return quietSince(lastAutoReplyAt, now) && quietSince(lastStaffReplyAt, now);
    }

    private static boolean quietSince(Instant last, Instant now) {
        return last == null || !now.isBefore(last.plus(QUIET));
    }

    private static Instant latest(Instant current, Instant at) {
        return current == null || at.isAfter(current) ? at : current;
    }
}
