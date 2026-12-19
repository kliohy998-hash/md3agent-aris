# Aris — a partir do MD3-Agent

Este repositório é uma cópia renomeada do projeto aberto
[MD3-Agent](https://github.com/huecoder/MD3-Agent), de huecoder,
licenciado sob GPL-3.0 (ver `LICENSE`, mantida idêntica à do upstream).

Base exata: commit `5a506dacbdbe69c44113afcacbddc4e5c25d7d86` do upstream.

O que mudou nesta cópia (Aris):

- Nome visível do app: `MD3 Agent` → `Aris` nos recursos de string
  (`app_name` e textos de "controle do celular" em todos os locales).
- Nome do projeto Gradle: `MD3Agent` → `Aris` (`settings.gradle.kts`).
- Versão: `versionCode 15 → 16`, `versionName 0.9.9 → 0.9.9-aris1`.
- Este arquivo `ARIS_NOTICE.md` e o workflow `.github/workflows/aris-build.yml`.

O que NÃO mudou:

- Código-fonte, funções, permissões e ícone do launcher são os do MD3-Agent upstream.
- `applicationId`, namespace e esquema de deep link OAuth continuam
  `dev.huecoder.md3agent` / `md3agent` (identidade interna do app).
- A `LICENSE` (GPL-3.0) está byte a byte idêntica à do upstream.

Nenhuma chave de API, conta ou crédito vem embutido: provedor e chave são
configurados no próprio aparelho.

## Aris 0.9.9-aris2 (mudanças sobre o aris1)

- A aba principal de chats vira **Agentes**: lista os agentes salvos e,
  ao tocar num agente, mostra só as conversas/histórico daquele agente,
  com busca de agentes, busca nas conversas dele, botão de nova conversa
  com esse agente, continuar a última conversa, editar agente e atalhos
  para memória/lembretes. As telas de gerenciamento de coleções (pastas,
  arquivados, lixeira) continuam como visões gerais acessíveis pelo menu.
- Nova aba **Team**: cria/edita/exclui um time com 1 coordenador + 2 ou
  mais agentes e um briefing. Ao executar, o briefing é enviado um por
  vez (sequencial) pelo chat/provedor real de cada membro no aparelho;
  cada contribuição fica salva na conversa daquele agente e erros por
  membro ficam visíveis. Depois o coordenador recebe as contribuições e
  escreve a síntese, salva na conversa dele e mostrada no card do time,
  com botão para abrir a conversa da síntese. Sem provedor/modelo
  configurado no aparelho, o Team mostra erro honesto e não envia nada.
  Times são salvos no mesmo `AgentSettings` (JSON existente, com campo
  novo com valor padrão), então continuam no backup do app.
- Removida a tela/seção **Sobre** (About) por completo: rota, enum de
  configurações, itens, strings `about_*`/`settings_about*` nos locales
  e os arquivos `AboutScreen.kt`, `AboutViewModel.kt` e `SecretTaps.kt`.
  A página de apresentação do onboarding (`onboarding_about_*`) foi
  mantida porque é a tela de boas-vindas, não a seção Sobre. O código de
  `feature/playground` ficou no fonte, mas sem rota de entrada (inalcançável).
  A `LICENSE` GPL-3.0 continua idêntica e este aviso permanece.
- Menu do chat ganhou **Limpar conversa** (só da conversa aberta, com
  confirmação), que apaga as mensagens daquela conversa e libera os
  anexos órfãos; apagar a conversa continua existindo.
- Busca por nome na tela Configurações › Agentes.
- Versão: `versionCode 16 -> 17`, `versionName 0.9.9-aris1 -> 0.9.9-aris2`.

Limites honestos desta versão:

- Memória e lembretes continuam **globais** do app (as tabelas não têm
  `agentId`); os atalhos na tela do agente abrem as telas globais.
- O rascunho de nova conversa continua único ("novo"); rascunhos por
  conversa já aberta funcionam como no upstream.
- Não há favoritos de agente (o upstream não tem esse mecanismo).
- A busca global de mensagens saiu da aba principal; continua nas
  telas de coleção. Não há copiar conversa inteira (exportar já existe).
- Se um membro travar esperando aprovação de ferramenta, o Team encerra
  aquela etapa com erro visível após ~180s, mesmo que a resposta venha
  depois na conversa dele.
- Nada de chave/conta/crédito embutido e nenhuma resposta simulada.


## Aris 0.9.9-aris3 (mudanças sobre o aris2)

- Sem aba/tela de conversas separada: a tela principal lista os agentes e
  tocar num agente abre direto a conversa dele. Cada agente tem uma única
  conversa salva, sempre reaberta (se o histórico antigo tem mais de uma
  para o mesmo agente, reabre a mais recente sem apagar as outras).
  Não há ação de nova conversa nem fork criando outra conversa para o
  mesmo agente; limpar conversa continua apagando só mensagens da
  conversa aberta, com confirmação.
- Removido o **Team** por completo (aba, tela, coordenador, briefing,
  síntese, arquivos e strings).
- Nova aba **Chat em grupo**: grupos com 2 ou mais agentes salvos, cada
  grupo com uma única conversa salva que reabre no mesmo lugar. Ao
  enviar, a mensagem vai um por vez para a conversa própria de cada
  agente pelo provedor/modelo daquela conversa (configurado no aparelho),
  e cada resposta aparece atribuída ao agente, em ordem, sem coordenador
  nem síntese. Sem provedor/modelo, aparece erro honesto daquele agente
  e nada é inventado.
- Versão: `versionCode 17 -> 18`, `versionName 0.9.9-aris2 -> 0.9.9-aris3`.

## Aris 0.9.9-aris4 (mudanças sobre o aris3)

- Correção do erro da foto (HTTP 503 "high demand" ao pedir "Crie um jogo
  de arma 3d"): 503/429 ganham novo plano de retentativa automática de até
  3 tentativas (`ReplyRetry.overloadedPlan`, independente da config
  `autoRetry`, sem mudar `plan()` genérico). Se ainda falhar, o erro é
  mostrado amigável no idioma do aparelho com o código HTTP, a mensagem do
  usuário continua salva na mesma conversa e há botão "Tentar de novo"
  que regenera a resposta daquela mensagem (trunca só a resposta com
  erro, sem duplicar a mensagem do usuário). O aviso de retentativa
  também usa o texto amigável.
- Cabeçalho compacto opaco dentro da própria altura (fim do texto da
  conversa vazando atrás do título/modelo).
- Painel do agente: tocar no nome/modelo no topo da conversa (compacto e
  clássico, e item no menu) abre o painel com nome, provedor/modelo,
  prompt/instruções, status do computador virtual e botões reais:
  computador virtual, editar agente, provedor/modelo, conversa única
  salva e limpar conversa (com confirmação). Na lista de agentes, cada
  agente ganhou botão de informações que abre o mesmo painel. Tocar no
  agente na lista continua abrindo direto a conversa dele.
- Computador virtual real por agente (E2B ou Instabox), configurado no
  aparelho: provedor, chave de API (salva criptografada AES-GCM com o
  cipher do app, removida de backups pela regra `SecretFields`, nunca
  embutida no APK/fonte), toggle "trabalhar no computador virtual",
  apagar chave salva, "Testar conexão" real e "Parar computador virtual".
  Botões "Entrar com Google"/"Entrar com e-mail" abrem SOMENTE o site
  oficial do provedor escolhido (e2b.dev / instabox.sh) no navegador;
  o app nunca coleta senha. Aviso visível de que precisa de conta de
  adulto e de que criar/rodar pode custar na conta do provedor.
  - E2B: `POST https://api.e2b.app/v2/sandboxes` (template
    `code-interpreter-v1`), connect `POST /v2/sandboxes/{id}/connect`
    (fallback v1 em 404), execução pelo envd Connect
    (`sandbox.e2b.app/process.Process/Start`, frames Connect, via
    `/bin/bash -lc`), parar = `DELETE` do sandbox. Docs oficiais:
    https://docs.e2b.dev/api-reference/sandboxes/create-sandbox-v2 e
    https://docs.e2b.dev/api-reference/sandboxes/connect-sandbox-v2
  - Instabox: `POST https://api.instabox.sh/v1/machines` com
    `X-API-Key` + `Idempotency-Key`, polling `GET /v1/operations/{id}`,
    exec `POST /v1/machines/{id}/exec` (o servidor roda com `bash -lc`),
    start/stop por operação; máquina parada volta sozinha no próximo
    exec após 409 `machine_not_running`. Docs oficiais:
    https://instabox.sh/docs/api-reference/introduction e
    https://instabox.sh/docs/api-reference/machines/create-a-sandbox
  - Nova tool `virtual_computer_run` (default OFF): só é ligada (AUTO)
    para um agente quando ele tem provedor + chave + toggle "trabalhar"
    ligados; sem isso, a tool nem roda e o agente/chat funcionam como
    no aris3. O `sandboxId`/máquina é persistido por agente e reusado.
  - Limite honesto: nenhum endpoint foi executado com conta real (sem
    chave de adulto disponível aqui); client implementado a partir das
    docs oficiais acima, sem endpoint inventado. Sem chave/conta/
    crédito embutido e sem simulação: sem configuração no aparelho, o
    teste/o trabalho no PC virtual falha com erro claro.
- Preservado do aris3: sem aba Conversas separada, chat ao tocar no
  agente, 1 conversa por agente, sem Team, chat em grupo intacto,
  agentes/conversas/grupos salvos.
- Versão: `versionCode 18 -> 19`, `versionName 0.9.9-aris3 -> 0.9.9-aris4`.
