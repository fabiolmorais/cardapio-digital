# 0017 — Cobrança do delivery por pedido

**Status:** aceita (30/11/2026). Vale junto com o ADR 0016 (RF50).

## Contexto

Os planos de salão têm preço fixo por número de mesas e o argumento "sem taxa por pedido". O delivery não cabe nesse modelo:

- **O nosso custo cresce com o número de pedidos.** Cada entrega gasta com mensagens do WhatsApp, a conversão do endereço e a rota, que custam o mesmo num açaí de R$ 20 e numa pizza de R$ 120. Num preço fixo, o restaurante com muito delivery dá prejuízo.
- **O valor para o dono também cresce com os pedidos.** Um preço fixo alto afasta quem está começando o delivery; um preço baixo não acompanha quem vende muito.

Houve três modelos em discussão:

1. **Porcentagem do faturamento do delivery**, com piso e teto. Acompanha o valor do pedido, mas pode não cobrir o custo nos pedidos baratos. Com o teto, dá prejuízo no volume alto. E soa como a comissão de um aplicativo, justamente o que o dono quer evitar.
2. **Pacote fixo com pedidos incluídos.** Previsível, mas difícil de explicar.
3. **Taxa fixa por pedido**, com mínimo mensal. Fica sempre acima do custo de cada pedido e mantém o discurso "sem % das suas vendas".

## Decisão

1. **Salão com preço fixo e delivery com taxa fixa por pedido.** O "sem taxa por pedido" passa a valer só para o salão.
2. **As taxas:**

   | Pedido | Até 1.000 pedidos no mês | Acima de 1.000 (30% a menos) |
   | --- | --- | --- |
   | Entrega | R$ 1,49 | R$ 1,04 |
   | Retirada | R$ 0,75 | R$ 0,52 |

   - A faixa conta entregas e retiradas somadas, e o desconto vale só para os pedidos acima de 1.000, não para o mês inteiro.
   - **Não há teto.** Com a taxa acima do custo de cada pedido, o volume alto nunca dá prejuízo.
3. **Qual pedido conta:** o pedido **aceito pelo restaurante**, mesmo que seja cancelado depois, porque o custo dos avisos e do endereço já aconteceu. Pedido recusado ou nunca aceito não conta.
4. **O mínimo mensal:**
   - **R$ 49** para quem tem plano de salão, só nos meses em que o delivery esteve ligado em algum momento. Quem nunca liga o delivery não paga nada a mais.
   - **R$ 119,90** no plano **Delivery** (sem salão), igual ao Essencial: ninguém paga menos que o plano de entrada. O plano Delivery tem os relatórios básicos, como o Pro.
5. **O mês é o mês civil no fuso do restaurante.** O delivery é cobrado mês a mês, mesmo para quem paga o plano de salão no anual.
6. **No teste grátis, o delivery não é cobrado.**
7. **Os valores ficam numa tabela de tarifas com vigência** (`delivery_tariff`), e não no código. Mudar o preço depois do piloto é uma linha nova com a data de início. O pedido é cobrado pela tarifa vigente no dia em que foi aceito.
8. **A cobrança é manual até a Efí**, como a ativação da assinatura:
   - um script (`docs/operacao/cobrar-delivery.sql`) calcula, para cada restaurante, os pedidos do mês, o valor e o mínimo, e tem um teste que roda o arquivo a cada build;
   - a tela **Assinatura** mostra ao dono os pedidos do mês até agora e a cobrança estimada.

## Consequências

- **A margem é alta.** Com o custo-alvo do ADR 0016 (abaixo de R$ 0,25 por entrega e de R$ 0,15 por retirada), a margem fica acima de 80% na entrega. Mesmo no pior cenário da pesquisa (R$ 0,49 por entrega), fica positiva.
- **O discurso de venda:** "sem % das suas vendas: R$ 1,49 por entrega". Para comparar: num pedido de R$ 60, uma comissão de 12% são R$ 7,20.
- **Para tíquete baixo, a taxa pesa mais:** R$ 1,49 num açaí de R$ 20 são 7,5%. Ainda assim, fica abaixo das comissões de aplicativo.
- **A especificação muda:**
  - a seção dos planos ganha a cobrança do delivery e o plano Delivery;
  - o "sem taxa por pedido" passa a falar só do salão;
  - a comparação com os concorrentes mostra as duas cobranças.
- **Os preços são de partida**, como os do salão, a validar com os primeiros restaurantes. A tabela de tarifas existe para isso.
