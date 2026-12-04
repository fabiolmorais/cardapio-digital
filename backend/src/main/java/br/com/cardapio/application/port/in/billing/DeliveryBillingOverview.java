package br.com.cardapio.application.port.in.billing;

import br.com.cardapio.domain.billing.model.DeliveryCharge;
import br.com.cardapio.domain.billing.model.DeliveryTariff;

import java.time.Instant;

/**
 * A cobrança do delivery vista pelo dono, na tela Assinatura.
 *
 * @param billingDay     o dia do fechamento de agora
 * @param nextBillingDay o dia escolhido que vale a partir do próximo fechamento (null sem troca)
 * @param periodStart    o início do período aberto (null se o delivery nunca foi ligado)
 * @param periodEnd      o fechamento do período aberto (null se o delivery nunca foi ligado)
 * @param trial          se o restaurante está no teste grátis agora (o que vem antes do fim dele não é cobrado)
 * @param estimate       a cobrança do período até agora (null se o delivery nunca foi ligado)
 * @param tariff         a tarifa de hoje
 * @param deliveryPlan   se está no plano Delivery (o mínimo é o dele)
 * @param overdue        se há fatura vencida: o link de delivery está parado
 */
public record DeliveryBillingOverview(int billingDay, Integer nextBillingDay, Instant periodStart, Instant periodEnd,
                                      boolean trial, DeliveryCharge estimate, DeliveryTariff tariff,
                                      boolean deliveryPlan, boolean overdue) {
}
