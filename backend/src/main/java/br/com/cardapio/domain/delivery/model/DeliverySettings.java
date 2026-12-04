package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.shared.exception.InvalidValueException;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Como o restaurante recebe pedidos de delivery e de retirada (ADR 0016). Nesta etapa, só a retirada:
 * o cliente busca no endereço do restaurante e paga lá.
 *
 * @param enabled             o delivery está ligado: o link do cardápio aceita pedidos nos horários
 * @param paused              ligado, mas sem aceitar pedidos novos agora (a cozinha cheia, por exemplo)
 * @param pickupAddress       onde o cliente busca; obrigatório para ligar
 * @param prepMinutes         o tempo de preparo padrão, que o restaurante confirma ao aceitar
 * @param payOnPickup         as formas de pagamento aceitas na retirada; pelo menos uma para ligar
 * @param autoAccept          o pedido vai direto para a cozinha, com o tempo padrão
 * @param payOnPickupKnownOnly pagar na retirada só quem já recebeu um pedido (contra trote)
 * @param courierAssembles    o entregador monta a própria viagem pelo celular (desligado: só a equipe, no painel)
 * @param hours               os horários da semana; sem horário, o delivery não abre
 */
public record DeliverySettings(
        DeliverySettingsId id,
        EstablishmentId establishmentId,
        boolean enabled,
        boolean paused,
        String pickupAddress,
        int prepMinutes,
        Set<PaymentMethod> payOnPickup,
        boolean autoAccept,
        boolean payOnPickupKnownOnly,
        boolean courierAssembles,
        List<DeliveryHours> hours,
        Instant updatedAt
) {

    public static final int DEFAULT_PREP_MINUTES = 30;
    public static final int MIN_PREP_MINUTES = 5;
    public static final int MAX_PREP_MINUTES = 180;
    public static final int ADDRESS_MAX = 200;
    public static final int MAX_HOURS = 21;

    public DeliverySettings {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(updatedAt);
        pickupAddress = pickupAddress == null || pickupAddress.isBlank() ? null
                : pickupAddress.strip().replaceAll("\\s+", " ");
        payOnPickup = payOnPickup == null || payOnPickup.isEmpty() ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(payOnPickup));
        hours = hours == null ? List.of() : List.copyOf(hours);
        if (pickupAddress != null && pickupAddress.length() > ADDRESS_MAX) {
            throw new InvalidValueException("O endereço vai até " + ADDRESS_MAX + " letras");
        }
        if (prepMinutes < MIN_PREP_MINUTES || prepMinutes > MAX_PREP_MINUTES) {
            throw new InvalidValueException("O tempo de preparo vai de " + MIN_PREP_MINUTES + " a "
                    + MAX_PREP_MINUTES + " minutos");
        }
        if (hours.size() > MAX_HOURS) {
            throw new InvalidValueException("São até " + MAX_HOURS + " horários na semana");
        }
        for (int i = 0; i < hours.size(); i++) {
            for (int j = i + 1; j < hours.size(); j++) {
                if (hours.get(i).overlaps(hours.get(j))) {
                    throw new InvalidValueException("Dois horários se cruzam: confira os horários de "
                            + DayNames.of(hours.get(j).day()));
                }
            }
        }
        if (enabled && pickupAddress == null) {
            throw new InvalidValueException("Para ligar o delivery, informe o endereço de retirada");
        }
        if (enabled && payOnPickup.isEmpty()) {
            throw new InvalidValueException("Para ligar o delivery, escolha pelo menos uma forma de pagamento");
        }
    }

    /** Os padrões de um restaurante que ainda não mexeu: desligado, 30 min, as três formas de pagamento. */
    public static DeliverySettings defaults(EstablishmentId establishmentId, Instant now) {
        return new DeliverySettings(DeliverySettingsId.newId(), establishmentId, false, false, null,
                DEFAULT_PREP_MINUTES, EnumSet.allOf(PaymentMethod.class), false, false, false, List.of(), now);
    }

    public DeliverySettings update(boolean newEnabled, String newPickupAddress, int newPrepMinutes,
                                   Set<PaymentMethod> newPayOnPickup, boolean newAutoAccept,
                                   boolean newPayOnPickupKnownOnly, List<DeliveryHours> newHours, Instant now) {
        return update(newEnabled, newPickupAddress, newPrepMinutes, newPayOnPickup, newAutoAccept,
                newPayOnPickupKnownOnly, courierAssembles, newHours, now);
    }

    public DeliverySettings update(boolean newEnabled, String newPickupAddress, int newPrepMinutes,
                                   Set<PaymentMethod> newPayOnPickup, boolean newAutoAccept,
                                   boolean newPayOnPickupKnownOnly, boolean newCourierAssembles,
                                   List<DeliveryHours> newHours, Instant now) {
        return new DeliverySettings(id, establishmentId, newEnabled, paused, newPickupAddress, newPrepMinutes,
                newPayOnPickup, newAutoAccept, newPayOnPickupKnownOnly, newCourierAssembles, newHours, now);
    }

    /** Pausa ou volta a aceitar pedidos novos, sem mexer no resto. */
    public DeliverySettings withPaused(boolean newPaused, Instant now) {
        return new DeliverySettings(id, establishmentId, enabled, newPaused, pickupAddress, prepMinutes, payOnPickup,
                autoAccept, payOnPickupKnownOnly, courierAssembles, hours, now);
    }

    /** Aceita pedido agora: ligado, sem pausa e dentro de um horário (no relógio do restaurante). */
    public boolean acceptsOrdersAt(LocalDateTime local) {
        return enabled && !paused && hours.stream().anyMatch(h -> h.contains(local));
    }

    /**
     * Fora do horário, quando abre de novo, para a resposta do WhatsApp: "O delivery abre hoje às
     * 18:00." (ou amanhã, ou no dia da semana). Aberto agora, desligado, pausado ou sem horário: null
     * (pausado não tem hora para voltar).
     */
    public String closedNoteAt(LocalDateTime local) {
        if (!enabled || paused || hours.isEmpty() || acceptsOrdersAt(local)) {
            return null;
        }
        LocalDateTime next = null;
        for (int days = 0; days <= 7; days++) {
            LocalDate date = local.toLocalDate().plusDays(days);
            for (DeliveryHours h : hours) {
                LocalDateTime opens = date.atTime(h.opens());
                if (h.day() == date.getDayOfWeek() && opens.isAfter(local) && (next == null || opens.isBefore(next))) {
                    next = opens;
                }
            }
            if (next != null) {
                break;
            }
        }
        if (next == null) {
            return null;
        }
        long days = ChronoUnit.DAYS.between(local.toLocalDate(), next.toLocalDate());
        String when = days == 0 ? "hoje" : days == 1 ? "amanhã" : DayNames.of(next.getDayOfWeek());
        return "Estamos fechados agora: o delivery abre " + when + " às "
                + next.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")) + ".";
    }

    /** Os nomes dos dias nas mensagens. */
    private static final class DayNames {
        private static final String[] NAMES = {"segunda", "terça", "quarta", "quinta", "sexta", "sábado", "domingo"};

        static String of(DayOfWeek day) {
            return NAMES[day.getValue() - 1];
        }
    }
}
