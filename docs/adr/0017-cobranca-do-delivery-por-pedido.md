# 0017 — Cobrança do delivery por pedido

**Status:** aceita (30/11/2026); revista no mesmo dia, depois da comparação com o Anota AI, a Goomer e o iFood: a tarifa passou de R$ 1,49 por entrega e R$ 0,75 por retirada para R$ 0,49 por pedido, e o mínimo de R$ 49 para R$ 29,90. Entraram também o dia de fechamento escolhido pelo restaurante, o vencimento, o atraso e a cobrança no cartão de crédito. Vale junto com o ADR 0016 (RF50).

## Contexto

Os planos de salão têm preço fixo por número de mesas e o argumento "sem taxa por pedido". O delivery não cabe nesse modelo:

- **O nosso custo cresce com o número de pedidos.** Cada entrega gasta com o WhatsApp, a conversão do endereço e a rota, que custam o mesmo num açaí de R$ 20 e numa pizza de R$ 120. Num preço fixo, o restaurante com muito delivery dá prejuízo.
- **O valor para o dono também cresce com os pedidos.** Um preço fixo alto afasta quem está começando o delivery; um preço baixo não acompanha quem vende muito.

Os modelos discutidos:

1. **Porcentagem do faturamento do delivery.** Pode não cobrir o custo nos pedidos baratos, e soa como a comissão de um aplicativo, justamente o que o dono quer evitar.
2. **Mensalidade fixa por faixa de pedidos**, como o Anota AI. Previsível e recorrente, mas cobra o mesmo de quem fica no começo e no fim da faixa.
3. **Taxa fixa por pedido**, com mínimo mensal. Fica sempre acima do custo de cada pedido e mantém o discurso "sem % das suas vendas".

Preços do mercado encontrados em 30/11/2026. As fontes são de terceiros e divergem em alguns valores.

| Concorrente | Como cobra | Valores |
| --- | --- | --- |
| Anota AI | Mensalidade por faixa de pedidos, sem taxa por pedido | até 150 pedidos R$ 99,99; até 250 R$ 199,99; acima R$ 299,99 |
| Goomer | Mensalidade fixa | grátis até 30 pedidos e R$ 1,39 por pedido a mais; planos pagos de R$ 99,90 a R$ 299,90 |
| iFood | Comissão | 12% com entrega própria (23% com o entregador deles), mais 3,2% do pagamento online |

A primeira versão deste ADR cobrava R$ 1,49 por entrega. Com isso, o OhChefe ficava mais caro que o Anota AI e a Goomer a partir de umas 70 entregas por mês. Para quem já usa o Anota AI, que é a objeção que o delivery responde, o preço não fazia sentido. Ao mesmo tempo, a revisão do ADR 0016 derrubou o custo do WhatsApp: o cliente escreve primeiro no número do próprio restaurante, que tem 1.000 respostas grátis por mês. O custo por pedido caiu para algo entre R$ 0,05 e R$ 0,15.

## Decisão

1. **Salão com preço fixo e delivery com taxa fixa por pedido.** O "sem taxa por pedido" passa a valer só para o salão.
2. **R$ 0,49 por pedido aceito**, de entrega ou de retirada.
   - Um preço só, fácil de explicar. A retirada custa um pouco menos para nós, mas a diferença em centavos não compensa duas tarifas.
   - **Sem teto e sem desconto por volume.** A taxa fica acima do custo de cada pedido, e o volume alto nunca dá prejuízo.
3. **Qual pedido conta:** o pedido **aceito pelo restaurante**, mesmo que seja cancelado depois, porque o custo dos avisos e do endereço já aconteceu. Pedido recusado ou nunca aceito não conta.
4. **O mínimo mensal:**
   - **R$ 29,90** para quem tem plano de salão (cerca de 61 pedidos), só nos períodos em que o delivery esteve ligado em algum momento. Quem nunca liga o delivery não paga nada a mais.
   - **R$ 119,90** no plano **Delivery** (sem salão), igual ao Essencial: ninguém paga menos que o plano de entrada. O plano Delivery tem os relatórios básicos, como o Pro.
5. **O restaurante escolhe o dia em que a fatura fecha**, de 1 a 28, para caber em todos os meses. O padrão é o dia 1.
   - O período da fatura vai de um fechamento ao seguinte, no fuso do restaurante. O mínimo vale por período.
   - O delivery é cobrado por período, mesmo para quem paga o plano de salão no anual.
   - Mudar o dia vale a partir do próximo fechamento. O período da troca fica mais curto ou mais longo, e o mínimo é proporcional aos dias.
6. **No teste grátis, o delivery não é cobrado.**
7. **Os valores ficam numa tabela de tarifas com vigência** (`delivery_tariff`), e não no código: o preço por pedido, o mínimo com plano de salão e o mínimo do plano Delivery. Mudar o preço depois do piloto é uma linha nova com a data de início. O pedido é cobrado pela tarifa vigente no dia em que foi aceito.
8. **Como recebemos:**
   - Os pedidos acumulam durante o período. No dia do fechamento, o valor do período vira uma **fatura**.
   - A tela **Assinatura** mostra ao dono os pedidos do período até agora, a cobrança estimada, o dia do fechamento e as faturas anteriores.
   - **Até a Efí, a cobrança é manual**, como a ativação da assinatura: um script (`docs/operacao/cobrar-delivery.sql`) calcula, para cada restaurante com fatura fechada, os pedidos do período, o valor e o mínimo, e tem um teste que roda o arquivo a cada build. O pagamento é combinado por fora (Pix ou transferência) e marcado como recebido.
   - **Com a Efí, a cobrança é recorrente**, e o dono escolhe uma de duas formas:
     - **Cartão de crédito:** o dono cadastra o cartão uma vez (a Efí guarda o cartão, e nós só um identificador dele). No fechamento, a fatura é cobrada direto no cartão, no valor do período.
     - **Pix Automático com valor variável:** o dono autoriza uma vez, com um valor máximo, e cada fatura é debitada sozinha. Uma fatura acima do máximo não é debitada; o dono recebe um Pix avulso e o aviso para subir o máximo.

     Os detalhes, inclusive se a Efí oferece o valor variável no Pix Automático e a cobrança de valor variável no cartão guardado, entram no ADR da integração com a Efí.
9. **Vencimento e atraso:**
   - A fatura vence **5 dias úteis depois do fechamento**, contando os feriados nacionais.
   - No cartão e no Pix Automático, a cobrança é tentada no fechamento. Se o cartão for recusado ou o débito não sair, o dono é avisado e pode pagar por Pix até o vencimento.
   - **Venceu sem pagamento: o link de delivery para de aceitar pedidos.** O cliente vê "o delivery está fechado agora", e os pedidos já aceitos seguem até o fim.
   - **O salão continua funcionando.** O plano de salão tem as regras próprias da assinatura. Um atraso no delivery não pune o salão.
   - No plano Delivery, que não tem salão, a regra é a mesma: para de aceitar pedidos.
   - Pago a fatura, o delivery volta a aceitar pedidos na hora.

- **Na D2.4 (04/12/2026):**
  - as tarifas ficam em `delivery_tariff`, com a data de início; o ciclo de cada restaurante em `delivery_billing` (o dia, o dia escolhido para o próximo fechamento e o início do período aberto, que começa na primeira vez que o delivery é ligado); o histórico de liga e desliga em `delivery_switch`; as faturas em `delivery_invoice`; e os feriados nacionais em `national_holiday` (até 2030; a Sexta-feira Santa muda a cada ano);
  - o período fecha à meia-noite do dia escolhido, no fuso do restaurante. O primeiro período vai da primeira vez que o delivery foi ligado até o próximo dia do fechamento. O período da troca do dia vai do fechamento antigo até o primeiro dia novo, por isso fica mais curto (até um mês);
  - o mínimo é inteiro num período de um mês, começando à meia-noite do dia do fechamento. Nos outros (o primeiro, o da troca, o que termina o teste grátis), é proporcional ao tempo cobrado, sobre 30 dias, sem passar do inteiro;
  - o fechamento é o script `docs/operacao/cobrar-delivery.sql` (um período por restaurante a cada vez; período sem nada a cobrar avança sem fatura), e o recebimento, o `receber-fatura-delivery.sql`. A estimativa da tela Assinatura faz a mesma conta em Java (`DeliveryCharge`), e um teste confere os dois;
  - fatura vencida fecha o link de delivery (o cliente vê "fechado"; o salão segue). Os avisos por e-mail da fatura fechada e dos 2 dias úteis antes do vencimento ficam para a publicação (Etapa 15), com o Resend; o plano Delivery (sem salão) ainda não existe, e o script já usa o mínimo dele quando o código do plano for `delivery`.

## Consequências

- **Margem:** com o custo-alvo do ADR 0016 (abaixo de R$ 0,15 por pedido), a margem fica entre R$ 0,34 e R$ 0,44 por pedido, cerca de 70% a 90%.
- **Comparação com o mercado:** só com entregas e tíquete de R$ 60.

  | Pedidos no mês | OhChefe | Anota AI | iFood Básico |
  | --- | --- | --- | --- |
  | 100 | R$ 49,00 | R$ 99,99 | R$ 720 |
  | 250 | R$ 122,50 | R$ 199,99 | R$ 1.800 |
  | 600 | R$ 294,00 | R$ 299,99 | R$ 4.320 |
  | 1.000 | R$ 490,00 | R$ 299,99 | R$ 7.200 |

  Até uns 600 pedidos por mês, o OhChefe é mais barato que o Anota AI e a Goomer, e tem o rastreio. Acima disso, fica mais caro. Se isso pesar nas vendas, a tabela de tarifas permite criar um desconto por volume sem mudar o código.
- **O discurso de venda:** "sem % das suas vendas: R$ 0,49 por pedido, com o motoboy no mapa".
- **O dono avisado antes:** a fatura fechada vai por e-mail e aparece no admin, com o vencimento. Faltando 2 dias úteis para vencer sem pagamento, sai um novo aviso, dizendo que o delivery para no vencimento.
- **A especificação muda:**
  - a seção dos planos ganha a cobrança do delivery e o plano Delivery;
  - o "sem taxa por pedido" passa a falar só do salão;
  - a comparação com os concorrentes mostra as duas cobranças.
- **Os preços são de partida**, como os do salão, a validar com os primeiros restaurantes.
