package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.time.Instant;
import java.util.Objects;

/**
 * O WhatsApp do restaurante (ADR 0016, seção 11): o número conectado à Cloud API da Meta e a resposta
 * automática. O número continua no app WhatsApp Business do restaurante (a coexistência); o OhChefe só
 * manda o link do cardápio e os avisos do pedido.
 *
 * @param phoneNumberId o identificador do número na Meta; null enquanto não conectou
 * @param displayPhone  o número que os clientes conhecem (para o link wa.me); null sem conexão
 * @param autoReply     responde à primeira mensagem do cliente com o link do cardápio
 * @param replyText     o texto da resposta, como o restaurante escreveu; null usa o padrão
 */
public record WhatsAppAccount(
        WhatsAppAccountId id,
        EstablishmentId establishmentId,
        String phoneNumberId,
        PhoneNumber displayPhone,
        Instant connectedAt,
        boolean autoReply,
        String replyText,
        Instant updatedAt
) {

    public static final int REPLY_MAX = 600;
    public static final int PHONE_NUMBER_ID_MAX = 40;

    public WhatsAppAccount {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(updatedAt);
        phoneNumberId = phoneNumberId == null || phoneNumberId.isBlank() ? null : phoneNumberId.strip();
        replyText = replyText == null || replyText.isBlank() ? null
                : replyText.strip().replace("\r\n", "\n").replaceAll("\n{3,}", "\n\n");
        if (replyText != null && replyText.length() > REPLY_MAX) {
            throw new InvalidValueException("A resposta vai até " + REPLY_MAX + " letras");
        }
        if (phoneNumberId != null && !phoneNumberId.matches("\\d{1," + PHONE_NUMBER_ID_MAX + "}")) {
            throw new InvalidValueException("Identificador do número inválido");
        }
        if ((phoneNumberId == null) != (displayPhone == null) || (phoneNumberId == null) != (connectedAt == null)) {
            throw new IllegalArgumentException("conectado tem o identificador, o número e a data");
        }
    }

    /** Quem ainda não mexeu: nada conectado, a resposta automática ligada com o texto padrão. */
    public static WhatsAppAccount defaults(EstablishmentId establishmentId, Instant now) {
        return new WhatsAppAccount(WhatsAppAccountId.newId(), establishmentId, null, null, null, true, null, now);
    }

    public boolean isConnected() {
        return phoneNumberId != null;
    }

    public WhatsAppAccount connect(String newPhoneNumberId, PhoneNumber newDisplayPhone, Instant now) {
        Objects.requireNonNull(newDisplayPhone);
        if (newPhoneNumberId == null || newPhoneNumberId.isBlank()) {
            throw new InvalidValueException("Informe o identificador do número");
        }
        return new WhatsAppAccount(id, establishmentId, newPhoneNumberId, newDisplayPhone, now, autoReply, replyText,
                now);
    }

    public WhatsAppAccount disconnect(Instant now) {
        return new WhatsAppAccount(id, establishmentId, null, null, null, autoReply, replyText, now);
    }

    /** Liga ou desliga a resposta automática e troca o texto (vazio volta ao padrão). */
    public WhatsAppAccount withAutoReply(boolean newAutoReply, String newReplyText, Instant now) {
        return new WhatsAppAccount(id, establishmentId, phoneNumberId, displayPhone, connectedAt, newAutoReply,
                newReplyText, now);
    }

    /** O texto padrão, com o nome do restaurante: o link entra depois do primeiro parágrafo. */
    public static String defaultReply(String restaurantName) {
        return "Oi! Este é o cardápio do " + restaurantName + " para pedir:\n\n"
                + "Se preferir falar com a gente, é só escrever aqui.";
    }

    /** O texto que o restaurante vê e edita: o dele ou o padrão. */
    public String replyTextOr(String restaurantName) {
        return replyText != null ? replyText : defaultReply(restaurantName);
    }

    /**
     * A resposta automática pronta: o primeiro parágrafo, o link do cardápio logo embaixo e o resto do
     * texto. Fora do horário, o aviso de quando abre entra depois do link.
     *
     * @param closedNote "O delivery abre hoje às 18:00." fora do horário; null aberto
     */
    public String reply(String restaurantName, String link, String closedNote) {
        String text = replyTextOr(restaurantName);
        int split = text.indexOf("\n\n");
        String first = split < 0 ? text : text.substring(0, split);
        String rest = split < 0 ? "" : text.substring(split + 2);
        StringBuilder out = new StringBuilder(first).append('\n').append(link);
        if (closedNote != null) {
            out.append("\n\n").append(closedNote);
        }
        if (!rest.isBlank()) {
            out.append("\n\n").append(rest);
        }
        return out.toString();
    }
}
