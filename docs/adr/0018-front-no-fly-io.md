# 0018 — O front no Fly.io, no lugar da Vercel

**Status:** aceita (03/12/2026). Muda a hospedagem do front decidida no ADR 0002 e na Etapa 15.

## Contexto

O front (Next.js) roda na Vercel desde a Etapa 15, e o back no Fly.io. Antes do primeiro cliente, a Vercel custa uns US$ 20 a 30 por mês: o plano gratuito (Hobby) proíbe uso comercial, e o Pro cobra por vaga, mesmo com o staging parado.

O mesmo dinheiro roda o front no Fly.io, onde o back já está. Uma máquina pequena (512 MB) que dorme sem uso custa perto de zero no staging, e a produção, sempre ligada, fica em uns US$ 3 a 5 por mês. As alternativas pesadas foram:

- **Cloudflare Workers** (US$ 5): o Next roda por um adaptador, e a própria Cloudflare passou a recomendar outro caminho para projetos novos. Partes do Next (imagens, limites de tamanho) podem dar trabalho.
- **Continuar na Vercel:** a melhor integração com o Next e as prévias por pull request, pelo preço acima.

No Fly, o Next roda como na máquina local, com o Node de verdade, sem adaptação.

## Decisão

1. **O front vai para o Fly.io**, num app próprio por ambiente (`ohchefe-web-staging`, depois o da produção), em São Paulo, como o back.
2. **O build é uma imagem Docker** com o Next em modo `standalone` (um servidor Node pequeno, só com o que roda). O modo só liga no Docker (`NEXT_OUTPUT_STANDALONE=1`): o `npm run start` local, o CI e o e2e não mudam.
3. **As variáveis `NEXT_PUBLIC_*` entram como argumentos de build**, porque ficam gravadas no JavaScript do navegador: o endereço da API e a chave pública do Sentry. O token de envio dos source maps ao Sentry entra como segredo de build e não fica em nenhuma camada da imagem.
4. **O servidor do Next chama a API pelo endereço público.** A rede interna do Fly (`.internal`) não passa pelo proxy e não acorda a máquina do back quando ela dorme.
5. **O staging dorme sem uso**, como o back (`auto_stop_machines = "suspend"`, volta em ~1 s), e **sem verificação de saúde pelo proxy**, que acordava a máquina a cada suspensão. Quem confere cada deploy é o workflow `Deploy staging`, chamando uma página que não usa a API.
6. **O deploy é o mesmo workflow do back** (`Deploy staging`), depois do CI verde na `main`, com uma variável de ligar (`FLY_WEB_STAGING_ENABLED`) e um token de deploy só do app do front (`FLY_WEB_API_TOKEN`).
7. **Sem prévia por pull request.** A validação do PR continua no CI (build, tipos, lint e os testes ponta a ponta) e na máquina local; depois do merge, o staging.
8. **A produção decide no momento de criar** se fica sempre ligada (o recomendado, para não ter a espera do primeiro acesso) e se usa a Cloudflare na frente como CDN dos arquivos estáticos.

## Consequências

- **Custo:** a Vercel sai (US$ 20 a 30 por mês). No staging, o front custa perto de zero.
- **Perdemos as prévias por pull request** e a CDN da Vercel. Os arquivos estáticos saem do servidor do Fly em São Paulo; se pesar na produção, a Cloudflare na frente resolve, sem mudar o código.
- **O domínio do front aponta para o Fly** (`staging.ohchefe.app.br`), com o certificado emitido pelo Fly, como o da API.
- **O cancelamento da Vercel** só acontece depois de o staging no Fly responder no domínio.
- A especificação (stack e hospedagem), o CLAUDE.md e `docs/operacao/staging.md` passam a dizer Fly.io para o front.
