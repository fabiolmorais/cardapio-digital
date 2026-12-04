# 0016 — Delivery, retirada e rastreio do entregador

**Status:** aceita (30/11/2026); revista no mesmo dia nas seções 3 e 11 (o cliente escreve primeiro no WhatsApp do próprio restaurante, depois da mudança de preços da Meta de 01/10/2026). Implementação antes da publicação e do piloto, nas etapas D1 a D6 do roadmap (RF46 a RF51). A cobrança está no ADR 0017.

## Contexto

O atendimento no salão está pronto, e a objeção mais comum na busca pelo piloto é: "já uso o Anota AI, que tem salão e delivery". O dono não quer dois sistemas, nem duas filas na cozinha.

O delivery entra com a mesma experiência do salão: o cardápio com vídeos, as opções dos produtos, a cozinha, a impressão e os relatórios. O diferencial é o **rastreio do entregador em tempo real**: o cliente vê o motoboy chegando no mapa, com a previsão de chegada. O iFood mostra isso para os entregadores dele. Para a frota do próprio restaurante, o rastreio acaba com o "cadê meu pedido?" no WhatsApp, que hoje toma o tempo de alguém da casa.

O delivery muda duas premissas do sistema:

- **O cliente deixa de ser anônimo.** Para entregar, o restaurante precisa do nome, do telefone e do endereço. Isso é dado pessoal, com as regras da LGPD.
- **O pedido não tem um lugar no salão.** Os relatórios somam o faturamento e as vendas por setor juntando a comanda com a mesa. O ADR 0015 resolveu o mesmo problema no balcão tratando-o como um lugar do salão, em vez de deixar a mesa da comanda vazia.

Também pesou o custo. Cada pedido de delivery gasta com serviços de fora: mensagens do WhatsApp, a conversão do endereço em coordenadas, o cálculo da rota e o mapa na tela. A pesquisa de 30/11/2026 mostrou que o custo depende mais de **como** a previsão de chegada é calculada do que do fornecedor. Recalcular a rota a cada minuto custa umas dez vezes mais do que calcular uma vez na saída.

## Decisão

### 1. A comanda ganha um canal, e o delivery é um lugar do restaurante

- A comanda ganha `channel`: `TABLE`, `COUNTER`, `DELIVERY` ou `PICKUP`.
  - Uma migração nova preenche `COUNTER` onde hoje está `at_counter = true` e `TABLE` no resto.
  - `at_counter` deixa de ser lido pelo código. A coluna é removida numa migração posterior, depois que nada mais a usar.
- Como o balcão, o delivery e a retirada são **lugares do restaurante**: `dining_table.kind` ganha `DELIVERY` e `PICKUP`.
  - O sistema cria os dois sozinho, no setor **Delivery**, quando o restaurante liga o delivery.
  - Eles não aparecem em Mesas e QR Codes nem no mapa do salão, e não contam no limite de mesas.
  - Assim, toda consulta que junta a comanda com o lugar continua funcionando. "Vendas por setor" passa a mostrar o setor Delivery.
  - "Mesas e ocupação" já filtra `kind = 'TABLE'`.
- Cada pedido de delivery ou de retirada é **uma comanda com um pedido**. A cozinha, a impressão, o cancelamento de itens e os relatórios usam o caminho de sempre.

### 2. O pedido de delivery

- Uma tabela `delivery_order`, uma linha por comanda de delivery ou de retirada, guarda:
  - o cliente;
  - o endereço **copiado** no pedido (texto e coordenadas);
  - a distância pela rota e a taxa de entrega;
  - a forma de pagamento e o troco;
  - a situação e os horários de cada passo;
  - a viagem do motoboy.
- O caminho do pedido:
  - entrega: **recebido → aceito → pronto → saiu para entrega → entregue**;
  - retirada: **recebido → aceito → pronto → retirado**;
  - em qualquer ponto antes do fim, **recusado** (antes de aceitar) ou **cancelado** (depois).
- O pedido só vai para a cozinha quando o restaurante **aceita**. O aceite define o tempo estimado de preparo. O restaurante pode ligar o aceite automático.
- O delivery tem as próprias configurações (`delivery_settings`):
  - ligado ou desligado e aberto agora;
  - horários;
  - pedido mínimo;
  - tempo de preparo padrão;
  - formas de pagamento na entrega;
  - pagamento na entrega só para clientes com pedido entregue antes (opcional, contra trote);
  - aceite automático.
- O cardápio é o mesmo do salão, com os mesmos preços. O produto ganha **"disponível no delivery"**, para o que não viaja bem. Preço próprio do delivery fica para depois.
- **Na D2.2 (04/12/2026):**
  - o pedido mínimo e as formas de pagamento na entrega ficaram na área de entrega (`delivery_area`, seção 4), ao lado das faixas, e não em `delivery_settings`: são regras só da entrega, e a retirada continua com as formas dela e sem mínimo. O mínimo conta só os itens, sem a taxa;
  - a opção contra trote vale para as duas: pagar na entrega ou na retirada só quem já recebeu um pedido;
  - o troco é sobre o total com a taxa;
  - o pedido guarda a cópia do endereço em texto (com o complemento e a referência), o ponto, a distância e a taxa daquela hora. O total da página do pedido e do painel é o dos itens de agora (um item cancelado sai) mais a taxa;
  - o ponto copiado no pedido segue a mesma regra do pino (seção 5): sai depois de 30 dias, e o texto fica. Na anonimização, o texto vira "Endereço anonimizado".
- **Na D2.3 (04/12/2026):**
  - "Saiu para entrega" e "Entregue" são marcados pela equipe no painel Delivery até o app do entregador (D3), que passa a marcar os dois;
  - a saída leva os itens prontos a entregues e guarda a hora (`dispatched_at`); a entrega fecha a comanda com a forma de pagamento do pedido e com a **taxa de entrega somada ao total**, para que ela entre nos relatórios de vendas. Pedido recusado ou retirado fecha sem taxa;
  - o cliente recebe pelo WhatsApp o aviso de "saiu", com o link da página do pedido, e o de "entregue", dentro da janela de 24 horas. O "pronto" da entrega não gera aviso: para o cliente, o que importa é a saída.
- **Na D3.1 (04/12/2026):**
  - o papel `COURIER` (Entregador) entra na equipe com nome e PIN, como garçom e cozinha; o dono e o gerente cadastram. Os endpoints da equipe listam os papéis aceitos, então o entregador não abre nenhuma tela do salão, da cozinha nem do delivery (403);
  - o celular do entregador é um aparelho do tipo `COURIER`. Como ele pode trabalhar para vários restaurantes, cada vínculo guarda o token num cookie próprio, `courier_<id do aparelho>`, com as mesmas proteções do `device_token` (HttpOnly, Secure, SameSite=Strict, caminho `/api/v1/auth`), e não mexe no `device_token`. A tela diz qual vínculo usar pelo id do aparelho; o id sozinho não vale nada sem o cookie;
  - `GET /api/v1/auth/courier-devices` (sem login, como as outras telas do PIN) lista os restaurantes válidos deste celular e apaga o cookie de vínculo desfeito. Cada token é conferido numa transação própria, porque o filtro por restaurante do Hibernate vale para a transação inteira;
  - no celular do entregador só entra entregador, e o entregador só entra no celular de entregador. O QR Code de convite de entregador abre `/entregador`, e não `/aparelho`;
  - o app do entregador (`/entregador`) mostra a lista de restaurantes, o vínculo de mais um e o PIN de cada um; depois do PIN, só "Nenhuma entrega com você agora", até as viagens da D3.2.
- **Na D3.2 (04/12/2026):**
  - a viagem é a tabela `delivery_trip` (o entregador, quem montou, a hora da saída e a do fim), com as paradas em `delivery_trip_stop` (a ordem; um pedido entra numa viagem só). O pedido de delivery não ganhou colunas: a viagem aponta para ele;
  - a equipe monta no painel Delivery: marca os pedidos de entrega prontos, escolhe o entregador e a ordem das paradas, e "Sair para entrega" faz todos saírem juntos (`POST /api/v1/delivery-trips`), cada um pelo mesmo passo da saída de um pedido só: os itens prontos vão a entregues e o cliente recebe o aviso de "saiu". É tudo ou nada: um pedido que não está mais pronto devolve 409 e nada sai. Uma viagem leva até 10 pedidos;
  - o entregador fica em uma viagem por vez (índice único parcial sobre as viagens na rua): o que está na rua aparece no painel com a hora da saída, mas só sai de novo quando a viagem dele terminar. O desenho mostrava "volta ~20:35"; a previsão da volta depende das rotas, e fica para a D4;
  - a coluna "Na rua" mostra cada viagem com as paradas na ordem; a entrega continua marcada pela equipe ("Entregue", em cada parada) até o app do entregador (D3.3). A entrega da última parada termina a viagem, com a viagem travada durante a conferência, para que duas entregas ao mesmo tempo não deixem a viagem aberta;
  - "Saiu para entrega" de um pedido só continua valendo (o restaurante sem entregador cadastrado, ou o motoboy de aplicativo); esse pedido vai para "Na rua" sem viagem.
- **Na D3.3 (04/12/2026):**
  - o app do entregador (`/entregador/inicio`) mostra a viagem dele na rua: as paradas na ordem, a próxima em destaque, com o endereço, a referência, o que receber, "Abrir no mapa" (o pino do pedido no Google Maps) e "Ligar". Os endpoints ficam em `/api/v1/courier/...`, só para o papel `COURIER`, e o entregador é sempre o vínculo de quem está logado: a parada de outro entregador não existe para ele (404);
  - "Entregue" usa o mesmo passo do painel (a comanda fecha com a taxa e o cliente é avisado) e pede confirmação, com o valor e a forma de pagamento. O desenho tinha "Desfazer"; ele ficou de fora, porque a entrega já fechou a comanda e avisou o cliente. Um engano se corrige com o gerente;
  - a tela fica acesa durante a viagem (Screen Wake Lock, pedido de novo quando a página volta a aparecer). O entregador não recebe o tempo real da equipe: a tela confere as entregas a cada 15 segundos e ao voltar para ela;
  - a opção "O entregador monta a viagem pelo celular" (`delivery_settings.courier_assembles`) vem desligada. Ligada, o entregador sem viagem vê os pedidos de entrega prontos, do mais antigo, e sai com os que escolher, na ordem da lista; a viagem é a mesma da D3.2, com ele como quem montou;
  - a lista de restaurantes do celular continua sem o resumo de cada um ("Viagem em andamento", "2 prontos") do desenho 16.1: ela é lida antes do PIN, só com o cookie do vínculo, e mostrar as entregas ali seria mostrá-las sem login.

### 3. O cliente se identifica pelo telefone

- **O caminho principal começa no WhatsApp do restaurante.** O restaurante divulga um link (na bio do Instagram, no Google, no adesivo da embalagem) que abre o WhatsApp dele com uma mensagem pronta, como "Quero ver o cardápio". O cliente envia, e respondemos com o link do cardápio de delivery.
  - O link de resposta carrega um token de uso único ligado ao telefone que escreveu. Ao abrir, o celular do cliente já está **identificado, sem código**: quem recebeu a mensagem naquele WhatsApp é o dono do número.
  - A mensagem do cliente não é cobrada e abre a **janela de 24 horas** em que os avisos do pedido saem como mensagens livres (seção 11).
- **Quem abre o link do cardápio direto**, sem ter escrito, informa o celular e confirma de um destes dois jeitos:
  - toca em "Confirmar pelo WhatsApp", que abre a conversa com "Confirmar meu pedido · código 4821" pronto. O cliente envia, sem custo para nós, e a janela de 24 horas abre;
  - se o WhatsApp estiver em outro aparelho, pede um **código** enviado por nós, que é uma mensagem paga. O código vale por 10 minutos, com limite de tentativas por telefone e por IP.
- Identificado, o celular ganha uma sessão longa (90 dias), num cookie `HttpOnly`, e não confirma de novo.
- O cliente (`customer`) é **do restaurante**, separado por `establishment_id` como todo dado. O mesmo telefone em dois restaurantes são dois clientes, e um restaurante nunca vê o outro.
- Os endereços ficam salvos (`customer_address`) para os próximos pedidos.
- Dados pessoais:
  - o nome, o telefone e o endereço aparecem só para a equipe do restaurante e para o motoboy da entrega, durante a entrega;
  - nunca vão para os logs;
  - o cliente sem pedido há 24 meses é anonimizado;
  - os scripts de exportação e de anonimização da LGPD passam a cobrir o cliente, os endereços e as posições.

### 4. Área e taxa por faixas de distância pela rota

- O restaurante define **faixas de distância** a partir do endereço dele (`delivery_fee_band`: até 2 km R$ 5, até 5 km R$ 8…). Fora da última faixa, não entrega.
- A distância é **pela rota**, de moto, do restaurante até o endereço. Em linha reta, um endereço do outro lado de um rio ou de uma avenida sem retorno parece perto e sai caro para o motoboy.
- Para o custo não crescer a cada carrinho aberto, a distância é calculada **uma vez por endereço**, quando o cliente confirma o pino, e fica guardada no endereço (`customer_address.route_distance_m`). Os pedidos seguintes daquele endereço usam a distância guardada.
- A distância é calculada de novo só quando o cliente muda o endereço ou o restaurante muda o próprio endereço. Nesse caso, as distâncias guardadas daquele restaurante são apagadas e recalculadas no próximo pedido de cada endereço.
- O pedido copia a distância e a taxa no momento em que é enviado.
- A consulta usa o mesmo serviço de rotas da previsão de chegada (`RoutingPort`, seção 7). Se os termos do serviço não permitirem guardar a distância, ela é calculada uma vez no fechamento de cada pedido, e não a cada carrinho aberto. Isso é conferido junto com os termos da geocodificação, antes da etapa D2.
- **Conferido em 04/12/2026:**
  - os termos do Google não trazem permissão para guardar a distância das rotas, e os do Mapbox parecem proibir guardar qualquer resultado sem contrato à parte;
  - por isso, a distância vem do **OpenRouteService**, com os dados do mapa aberto (OpenStreetMap), cuja licença permite guardar o resultado. O plano gratuito tem 2.000 rotas por dia. Ele não tem perfil de moto: usamos o de carro, e a diferença fica dentro da folga das faixas;
  - o plano desta seção continua: a distância é calculada uma vez por pino e guardada no endereço;
  - se o OpenRouteService não der conta (limite, qualidade), a alternativa é o Google sem guardar nada, recalculando a cada pedido fechado: cerca de R$ 0,03 por pedido, ainda dentro do alvo.

### 5. O endereço: CEP, Google e o pino confirmado

- O cliente digita o **CEP**, e a rua vem de um serviço gratuito de CEP.
- O número e o complemento ele completa. Uma consulta de geocodificação do **Google** posiciona o pino.
- O cliente **confirma o pino no mapa**, arrastando se precisar. A coordenada salva é a do pino confirmado.
- O OpenStreetMap tem pouca numeração de casa no Brasil, então aqui fica o Google, mesmo pago (cerca de US$ 5 a cada 1.000, com 10.000 grátis por mês, em 30/11/2026).
- **Antes da etapa D2**, conferir nos termos do Google se podemos guardar a coordenada do pino confirmado sem prazo. Os termos limitam guardar o resultado da geocodificação, e o pino ajustado pelo cliente pode ser tratado de outro jeito. Se não puder, guardamos o endereço e geocodificamos de novo depois do prazo.
- **Conferido em 04/12/2026:** os termos do Google deixam guardar as coordenadas por **até 30 dias** (o `place_id` pode ficar para sempre). Decidimos:
  - o pino confirmado vale 30 dias. Uma tarefa agendada apaga, a cada hora, o pino e a distância dos endereços confirmados há mais tempo;
  - o endereço escrito fica, e o próximo pedido pede para o cliente **confirmar o pino de novo**. É uma consulta a mais ao Google, que ainda confere se o endereço continua certo;
  - o mapa para arrastar o pino, na D2, é o **Leaflet** com o mapa do OpenStreetMap, que já usamos na tela de Presença: sem dependência nova. O MapLibre com o Protomaps (seção 10) continua para a D4, e o pino passa para ele lá, antes de o volume pesar nos servidores do OpenStreetMap;
  - o CEP vem do **ViaCEP**, gratuito e sem chave;
  - para desenvolver e testar, um simulador local responde no lugar do ViaCEP, do Google e do OpenRouteService (`GEO_PROVIDER=fake`, só com banco local), como a caixa de saída das mensagens.

### 6. O entregador usa o próprio celular, ligado a vários restaurantes

- Um papel novo na equipe: `COURIER` (Entregador). O tipo de aparelho ganha `COURIER`.
- O motoboy usa o **próprio celular**. O restaurante pode emprestar um, mas não precisa.
- O vínculo é o de hoje: o código de 6 números ou o QR Code, e depois o PIN. Para estar em **vários restaurantes**, o app do entregador guarda um vínculo por restaurante, cada um um `device` daquele restaurante, lado a lado no mesmo celular. Não muda o modelo de aparelhos nem a separação entre restaurantes.
- O restaurante desvincula, e o acesso àquele restaurante acaba na hora.
- O entregador vê **só as próprias entregas**:
  - o nome e o telefone do cliente, o endereço e o complemento;
  - o que cobrar e o troco.

  Não vê o resto do painel, preços de outros pedidos nem relatórios.

### 7. Viagens com várias entregas e a previsão de chegada

- O restaurante (ou o próprio motoboy, se o restaurante permitir) junta os pedidos prontos numa **viagem** (`delivery_trip`), com as paradas em ordem.
- Na saída, o servidor pede **uma rota com todas as paradas** ao serviço de rotas. A resposta traz o tempo de cada trecho e o desenho do caminho, que ficam guardados na viagem.
- **Daí em diante, a previsão é calculada pelo nosso servidor**, comparando a posição do motoboy com o desenho da rota.
- A rota só é pedida de novo se o motoboy sair do caminho (mais de 200 m dele) ou se atrasar muito em relação ao previsto, e **no máximo uma vez a cada 2 minutos por viagem**.
- O motoboy marca cada entrega ao entregar. O cliente vê "você é a 2ª entrega" e a previsão até a casa dele.
- O serviço de rotas começa pela **API de rotas do Google ou do Mapbox**. A escolha é feita na etapa D4, pelo preço e pela qualidade das rotas de moto em São Paulo naquele momento. A distância da taxa (seção 4) já usa o OpenRouteService desde a D2; a D4 decide se a rota da viagem fica nele também.
- A rota fica atrás de uma **porta** (`RoutingPort`). Um servidor de rotas próprio (OSRM ou Valhalla com o mapa do Brasil) entra no lugar sem mexer no resto, quando o volume justificar. Pela estimativa de 30/11/2026, isso acontece com dezenas de milhares de entregas por mês, porque o servidor custa cerca de US$ 264 por mês.

### 8. A posição do motoboy: só durante a entrega

- O app manda a posição a cada 5 a 10 segundos **só com uma viagem em andamento**, com um aviso fixo na tela. O servidor recusa posição sem viagem ativa. Ao terminar a viagem, o app para de coletar.
- O servidor guarda:
  - a **última posição** de cada motoboy;
  - os **pontos da viagem**, apagados depois de 7 dias. Servem para resolver o "não chegou" e para medir quanto as entregas levaram de verdade.

  O servidor também descarta posições impossíveis, como um salto de quilômetros em segundos.
- Os eventos de tempo real carregam só o mínimo: a viagem, o motoboy, a coordenada e a hora.
  - Vão para o **canal do restaurante**, com o mapa dos motoboys.
  - Vão para o **canal de cada pedido da viagem**, onde o cliente acompanha.
  - Saem no máximo a cada 5 segundos por viagem.
- O cliente vê a posição do motoboy só enquanto o pedido dele está numa viagem em andamento, e nunca o endereço dos outros clientes.
- As posições passam pelo mesmo LISTEN/NOTIFY de hoje. Se o volume apertar, o recebimento das posições roda num processo separado da mesma aplicação, e o LISTEN/NOTIFY pode ser trocado por um mensageiro dedicado. As duas trocas são de adaptador, não de arquitetura.

### 9. Dois apps para o motoboy: o PWA e o APK Android

- **PWA:** a tela do entregador no app de hoje. Mantém a tela acesa durante a viagem (Wake Lock) e manda a posição enquanto o app está aberto. Serve para começar e para quem não instalar o APK.
- **APK Android:** a mesma tela, empacotada com o **Capacitor** e um plugin de localização em segundo plano (serviço em primeiro plano com notificação fixa, como pede o Android). Manda a posição com a tela bloqueada e com outro app aberto.
  - No piloto, o APK é **baixado do site do OhChefe**, assinado por nós. O motoboy permite "instalar de fontes desconhecidas".
  - A Play Store vem depois, quando o rastreio estiver provado: a localização em segundo plano passa por uma revisão do Google.
  - Quase todos os motoboys usam Android, por isso não há app de iPhone nesta versão. No iPhone, o motoboy usa o PWA.
- Esta é a **primeira exceção** a "nada exige app nativo": vale só para o entregador e é opcional. O resto do sistema continua no navegador.

### 10. O cliente acompanha pela página do pedido

- Cada pedido tem uma página pública com um **token aleatório** (`/p/{token}`), que mostra:
  - a situação, os itens e o total;
  - a previsão;
  - na entrega, o mapa com o motoboy chegando.
- O mapa é desenhado com **MapLibre**, a partir de um arquivo de mapa do Brasil (**Protomaps**, formato PMTiles) guardado no **Cloudflare R2**, que já usamos e não cobra pela saída de dados. Não há serviço de mapa pago na tela.
- O mapa carrega só quando é preciso, para não pesar na página: na tela do pedido, depois que o pedido sai, e na tela da equipe.

### 11. Os avisos pelo WhatsApp

- Usamos a **API oficial do WhatsApp (Cloud API da Meta)**, direto, sem intermediário. Ferramentas que conectam o WhatsApp do restaurante como o WhatsApp Web, sem a API, ficam de fora: vão contra as regras da Meta e o número pode ser bloqueado.
  - Reavaliado em 04/12/2026 (Evolution API e similares), e mantido fora. O banimento cai sobre o **número do restaurante**, que costuma ser o principal canal de venda dele, e não sobre o OhChefe.
  - "Se bloquear, a gente migra para a Meta" não funciona: o número banido em geral também fica barrado na API oficial. A migração só é tranquila enquanto o número está bom.
  - O nosso uso é exatamente o que a Meta procura: avisos automáticos em volume, em vários números. Cada mudança do protocolo derruba as sessões, e é preciso ler o QR Code de novo em cada restaurante.
  - A vantagem dessas ferramentas, o restaurante seguir no app do celular, a coexistência oficial já entrega.
- **Cada restaurante usa o próprio número.** O OhChefe se cadastra como **provedor de tecnologia** da Meta, e o restaurante conecta o número dele uma vez, pela tela de cadastro da Meta dentro da gestão do delivery.
  - O número continua no **app WhatsApp Business** do celular do restaurante, ao mesmo tempo que na API (a "coexistência" da Meta, lançada em 2025). É por ele que os atendentes conversam com os clientes.
  - Antes da etapa D1, confirmar como a coexistência funciona hoje: as limitações, se as mensagens enviadas pelo app continuam sem cobrança e se a API recebe uma cópia delas. Sem a coexistência, o restaurante precisaria de um número só para o delivery.
- **Por que o número do restaurante, e não um número único do OhChefe.** Pelo que encontramos em 30/11/2026, nos preços da Meta desde 01/10/2026:
  - a mensagem que o cliente manda é grátis;
  - as **respostas livres dentro da janela de 24 horas** têm **1.000 grátis por mês, por número**, renovadas todo mês, e depois custam a tarifa de utilidade (cerca de R$ 0,035 no Brasil);
  - os modelos de mensagem (utilidade ou autenticação), que são a única forma de escrever fora da janela, custam cerca de R$ 0,035 cada, e passaram a ser cobrados também dentro da janela.

  Com um número único, todos os restaurantes dividiriam as mesmas 1.000. Com o número de cada um, cada restaurante tem as suas: cerca de 250 pedidos por mês sem custo de WhatsApp, com umas 4 mensagens por pedido.

  Essas regras vêm de fontes de terceiros e mudaram duas vezes desde 2025. São conferidas na página da Meta antes da etapa D1.
- **Dentro da janela, só mensagens livres.** Fora dela, o modelo pago, só quando não há outro jeito.
- **Resposta automática, e não um chatbot.** O OhChefe não conversa nem tenta entender a mensagem do cliente. Ele só manda o link do cardápio, com estas regras:
  - a **primeira mensagem do cliente**, de qualquer conteúdo ("oi", "tem pizza?", "Quero ver o cardápio"), recebe uma resposta só, com o link do cardápio e um convite para escrever ali se preferir falar com a equipe;
  - **não responde de novo** enquanto o link enviado valer (12 horas). O cliente que manda dez mensagens recebe o link uma vez;
  - **fica quieto se um atendente já respondeu** naquela conversa nas últimas 12 horas, para não atropelar a conversa. Para isso, usa a cópia das mensagens enviadas pelo app que a API recebe na coexistência;
  - **fora do horário do delivery**, a resposta diz quando abre e manda o link do cardápio para ver;
  - **o restaurante pode desligar** a resposta automática e editar o texto dela, sem tirar o link.

  Os avisos do pedido (aceito, pronto, saiu, entregue, recusado) são outra coisa: mensagens ligadas ao pedido, e não respostas.
- **Sem caixa de conversa no painel do OhChefe.** O atendente conversa pelo app WhatsApp Business de sempre.
  - Pelo que encontramos, as mensagens enviadas pelo app na coexistência não são cobradas. As enviadas pela API contam nas 1.000 grátis e depois custam a tarifa de utilidade.
  - Uma conversa de dúvida pode ter dez mensagens ou mais. Pela API, ela gastaria a cota que sustenta os avisos dos pedidos.
  - Uma caixa de conversa própria só volta à mesa se a coexistência não servir.
- **Mensagens enviadas:**
  - a resposta com o link do cardápio;
  - pedido aceito, com o tempo estimado;
  - pronto para retirada;
  - saiu para entrega, com o link da página;
  - entregue;
  - recusado ou cancelado.

  O resto aparece na página do pedido e nos avisos do navegador (web push, que já usamos), que não custam nada.
- **Se a janela fechar antes do fim do pedido**, o que é raro num delivery, só o "saiu para entrega" e o "recusado ou cancelado" saem como modelo pago. Os outros ficam na página.
- **Bloqueios:**
  - ser provedor de tecnologia e ter a conta Business verificada exigem o **CNPJ**;
  - os modelos de mensagem precisam da aprovação da Meta.

  Até lá, o desenvolvimento usa o número de teste da Meta.
  - Em 04/12/2026, a conta do Facebook que usaríamos estava proibida de criar portfólios empresariais, e a Meta não aceitou revisar. Sem portfólio, não dá nem para pegar o número de teste.
  - Por isso, **o WhatsApp é desenvolvido e testado com o simulador local** (a conexão manual, a mensagem de teste e a caixa de saída de desenvolvimento) até o CNPJ.
  - O portfólio do OhChefe será criado junto com o CNPJ, por uma conta do Facebook sem restrição, que depois dá acesso a quem desenvolve.
  - Não se cria uma segunda conta pessoal para contornar a restrição: é contra as regras da Meta e arriscaria o portfólio e a conexão de todos os restaurantes.
- O envio fica atrás de uma **porta** (`MessagingPort`). No ambiente local, as mensagens vão para o log, sem o telefone, como os e-mails de hoje.

### 12. Pagamento

- **Na entrega ou na retirada:** dinheiro (com o troco informado), cartão na maquininha ou Pix do restaurante. O restaurante escolhe as formas que aceita.
- **Online:** Pix e cartão, na etapa D6, junto com a integração da Efí. Como o dinheiro vai para a conta de cada restaurante, e não para a nossa, o modelo da Efí para isso é decidido num ADR próprio.

### 13. Planos

- O delivery, a retirada e o rastreio estão em **todos os planos de salão**, inclusive o Essencial.
- Há um plano novo, **Delivery**, para quem não tem salão.
- A cobrança por pedido está no ADR 0017.

### 14. Arquitetura

- Continua o **monolito hexagonal** (ADR 0001). O delivery entra como novas partes do domínio (`delivery`, `courier`, `customer`) e novas portas:
  - `GeocodingPort`, `RoutingPort` e `MessagingPort`;
  - a busca do CEP.
- Microsserviços não se justificam com um time pequeno. Os pontos que vão apertar primeiro têm saída dentro do monolito:
  - o volume de posições;
  - o LISTEN/NOTIFY;
  - o banco.

## Consequências

- **Custo-alvo:** abaixo de **R$ 0,15 por pedido**, para a tarifa de R$ 0,49 do ADR 0017 ter margem. Pela pesquisa de 30/11/2026, a entrega custa:

  | Item | Custo por entrega |
  | --- | --- |
  | WhatsApp, quando o cliente escreveu primeiro e o número ainda tem cota | ~R$ 0 |
  | WhatsApp, quando o cliente entrou direto ou a cota acabou | ~R$ 0,07 a 0,14 |
  | Endereço e distância pela rota | ~R$ 0,01 a 0,02 |
  | Rota | ~R$ 0,01 a 0,05 |
  | Mapa | ~R$ 0 |

  Uma métrica acompanha as consultas pagas por pedido, e um alerta dispara se a média passar do alvo.
- **Dependências novas**, cada uma justificada no pull request da sua etapa:
  - no front: MapLibre e o leitor de PMTiles;
  - no app do entregador: o Capacitor e o plugin de localização em segundo plano;
  - serviços de fora: Google (geocodificação e talvez rotas), OpenRouteService (a distância da taxa), Mapbox (talvez rotas), Meta (WhatsApp) e o ViaCEP.
- **A LGPD fica mais pesada.**
  - A política de privacidade e os termos de uso, adiados até o CNPJ, passam a ser obrigatórios antes de o delivery ir ao ar.
  - Os textos precisam falar do telefone, do endereço e da localização do entregador.
- **O CNPJ bloqueia o WhatsApp de verdade.** O delivery pode ser desenvolvido e testado localmente, mas só vai ao ar depois da verificação da conta Business e do cadastro como provedor de tecnologia.
- **Conectar o número é um passo novo para o restaurante.** A configuração do delivery precisa guiar esse passo, e o suporte precisa saber ajudar.
- **A especificação deixa de dizer "nada exige app nativo".** Passa a dizer que só o entregador tem um app Android opcional.
- **O que fica para depois:**
  - integração com iFood e outros aplicativos;
  - entregadores de terceiros (Uber Direct, Loggi);
  - preço próprio do delivery;
  - app de iPhone para o entregador;
  - agendamento de pedido;
  - cupons;
  - o servidor de rotas próprio.
