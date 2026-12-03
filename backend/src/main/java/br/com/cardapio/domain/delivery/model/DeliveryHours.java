package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.shared.exception.InvalidValueException;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Um horário do delivery num dia da semana, no relógio do restaurante. Fechar antes de abrir quer
 * dizer que passa da meia-noite: sexta das 18:00 às 00:30 vale até 00:30 do sábado.
 */
public record DeliveryHours(DayOfWeek day, LocalTime opens, LocalTime closes) {

    public DeliveryHours {
        Objects.requireNonNull(day);
        Objects.requireNonNull(opens);
        Objects.requireNonNull(closes);
        if (opens.equals(closes)) {
            throw new InvalidValueException("O horário precisa abrir e fechar em horas diferentes");
        }
    }

    /** Passa da meia-noite. */
    public boolean crossesMidnight() {
        return closes.isBefore(opens);
    }

    /** O delivery está aberto neste instante do relógio do restaurante, por este horário. */
    public boolean contains(LocalDateTime local) {
        LocalTime time = local.toLocalTime();
        if (!crossesMidnight()) {
            return local.getDayOfWeek() == day && !time.isBefore(opens) && time.isBefore(closes);
        }
        return (local.getDayOfWeek() == day && !time.isBefore(opens))
                || (local.getDayOfWeek() == day.plus(1) && time.isBefore(closes));
    }

    /** Os dois horários se cruzam no mesmo dia (considerando a passagem da meia-noite). */
    boolean overlaps(DeliveryHours other) {
        return minutesOfWeek().overlaps(other.minutesOfWeek());
    }

    private Span minutesOfWeek() {
        int start = (day.getValue() - 1) * 24 * 60 + opens.getHour() * 60 + opens.getMinute();
        int length = (int) Duration.between(opens, closes).toMinutes();
        if (length <= 0) {
            length += 24 * 60;
        }
        return new Span(start, start + length);
    }

    private record Span(int start, int end) {
        private static final int WEEK = 7 * 24 * 60;

        boolean overlaps(Span other) {
            // Os dois podem passar do fim da semana (domingo para segunda): compara também deslocado.
            for (int shift : new int[] {-WEEK, 0, WEEK}) {
                if (start < other.end + shift && other.start + shift < end) {
                    return true;
                }
            }
            return false;
        }
    }
}
