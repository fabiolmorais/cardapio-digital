# Assinaturas no piloto

Até a cobrança automática pela Efí (fase 2), o pagamento da assinatura é combinado por fora (Pix ou transferência) e a ativação é feita por nós, com um script SQL. Nenhuma rota nova fica exposta na internet para isso.

## Como funciona para o restaurante

1. O cadastro começa com **14 dias de teste grátis**, com os limites do Pro.
2. Na tela **Assinatura** do admin, o dono escolhe o plano e o ciclo (mensal ou anual). A escolha fica registrada, à espera do pagamento; os limites continuam os do plano atual.
3. Os avisos por e-mail saem 3 dias antes, 1 dia antes e no fim do teste (até a Etapa 15, só registrados no log).
4. Depois do fim do que está coberto (o teste ou o período pago), há **7 dias de tolerância** com tudo funcionando e o aviso "assinatura pendente" no admin.
5. Passada a tolerância, a página da mesa para de chamar e pedir; o painel e a gestão continuam abrindo.

## Quem escolheu um plano e espera o pagamento

```sql
SELECT e.name AS restaurante, e.slug, p.name AS plano, s.requested_cycle AS ciclo, s.requested_at AS escolhido_em,
       o.email
FROM subscription s
JOIN organization o ON o.id = s.organization_id
JOIN establishment e ON e.organization_id = s.organization_id
JOIN plan p ON p.id = s.requested_plan_id
ORDER BY s.requested_at;
```

## Ativar ou renovar, depois do pagamento

```bash
psql "$DATABASE_URL" -v slug=sakura-sushi -f docs/operacao/ativar-assinatura.sql
```

O script ([ativar-assinatura.sql](ativar-assinatura.sql)) passa para o plano escolhido, marca como paga por 1 mês (ou 1 ano) a partir do fim do que já estava coberto e limpa a escolha. A resposta mostra o restaurante, o plano, o ciclo e até quando está pago. O teste `ActivationScriptTest` roda este mesmo arquivo a cada build.

Para um plano diferente do escolhido (combinado por telefone, por exemplo), registre a escolha antes, pelo próprio dono na tela, ou ajuste `requested_plan_id` e `requested_cycle` no banco e rode o script.

## Cancelar

```sql
UPDATE subscription s SET status = 'CANCELED'
FROM establishment e WHERE e.organization_id = s.organization_id AND e.slug = 'sakura-sushi';
```

A mesa para na hora (sem tolerância). Para voltar, rode o script de ativação.

## Cobrança do delivery

O delivery é cobrado por pedido aceito, com mínimo por período (ADR 0017): R$ 0,49 por pedido e mínimo de R$ 29,90 com plano de salão, só nos períodos em que o delivery esteve ligado. Os valores ficam na tabela `delivery_tariff`, com a data de início: para mudar o preço, insira uma linha nova. O teste grátis não é cobrado.

Cada restaurante escolhe na tela **Assinatura** o dia em que a fatura fecha (1 a 28; o padrão é o dia 1). A tela mostra o período aberto, os pedidos até agora, a estimativa e as faturas anteriores.

### Fechar as faturas

Rode todo dia (ou pelo menos no dia seguinte a cada fechamento):

```bash
psql "$DATABASE_URL" -f docs/operacao/cobrar-delivery.sql
```

O script ([cobrar-delivery.sql](cobrar-delivery.sql)) fecha, para cada restaurante cujo período terminou, a fatura com os pedidos aceitos, o mínimo e o vencimento em 5 dias úteis (sem sábados, domingos e os feriados nacionais de `national_holiday`, que vai até 2030). A resposta mostra o restaurante, o período, os pedidos, o valor e o vencimento. Um período sem nada a cobrar avança sem fatura. Ele fecha um período por restaurante a cada vez: se ficou mais de um sem rodar, rode de novo até não sair nenhuma linha. O teste `DeliveryBillingFlowTest` roda este mesmo arquivo a cada build.

Mande a cobrança ao dono (Pix ou transferência) com o valor e o vencimento. Venceu sem pagamento: o link de delivery para de aceitar pedidos (o cliente vê "fechado"), e o salão continua funcionando.

### Faturas em aberto

```sql
SELECT e.name AS restaurante, e.slug, i.period_start, i.period_end, i.orders AS pedidos,
       round(i.amount_cents / 100.0, 2) AS fatura_reais, i.due_date AS vencimento
FROM delivery_invoice i
JOIN establishment e ON e.id = i.establishment_id
WHERE i.paid_at IS NULL
ORDER BY i.due_date;
```

### Marcar como recebida

```bash
psql "$DATABASE_URL" -v slug=sakura-sushi -f docs/operacao/receber-fatura-delivery.sql
```

O script ([receber-fatura-delivery.sql](receber-fatura-delivery.sql)) marca como pagas todas as faturas em aberto do restaurante. Com isso, o link de delivery volta a aceitar pedidos na hora.
