# Halis — a partir do MD3-Agent

Este repositório é uma cópia renomeada e melhorada do projeto aberto
[MD3-Agent](https://github.com/huecoder/MD3-Agent), de huecoder,
licenciado sob GPL-3.0 (ver `LICENSE`, mantida idêntica à do upstream).

Base exata (upstream): commit `5a506dacbdbe69c44113afcacbddc4e5c25d7d86`
do repositório `huecoder/MD3-Agent`.

Linhagem desta cópia (fork `kliohy998-hash/md3agent-aris`, branch `halis`,
criada a partir da branch `aris`):

- `6020f64` Aris rename sobre o MD3-Agent `5a506da` (GPL-3.0 preservada)
- `ab22440` Aris 0.9.9-aris2: agentes primeiro, aba Team, tela Sobre removida
- `3104229` Aris 0.9.9-aris3: chat ao tocar no agente, uma conversa salva por
  agente, chat em grupo persistente com 2+ agentes
- `53cfb59` Aris 0.9.9-aris4: retry de erro de provedor em português sem
  perder/duplicar mensagens, cabeçalho opaco, painel do agente ao tocar em
  nome/modelo, computador virtual E2B/Instabox por agente (chave só no
  aparelho, digitada por um adulto)
- `fb8c174` correção `JsonPrimitive.intOrNull` (propriedade, não função)
- `a459a6e` CI: testes unitários antes do `assembleDebug`

O que mudou no Halis 1.0.0-halis1 (branch `halis`, sobre `a459a6e`):

- Nome visível do app: `Aris` -> `Halis` em todos os locales de
  `strings.xml` (`app_name` e textos de "controle do celular"); nome do
  projeto Gradle: `Aris` -> `Halis` (`settings.gradle.kts`).
- Céu animado Halis (`feature/sky/`): fundo animado opaco atrás das telas
  principais, com fases pelo horário local do aparelho — noite profunda
  com estrelas (00:00-05:00), amanhecer (05:00-07:00), dia azul
  (07:00-17:30), pôr do sol com sol baixo laranja/rosa/roxo
  (17:30-19:00) e noite com estrelas e lua (19:00-24:00); sol e lua
  seguem sua trajetória pela hora; tema escuro é forçado nas fases de
  noite e no modo Chuva. As barras superiores de Agentes/Arquivos/Grupo/
  Configurações ficam transparentes sobre o céu; o cabeçalho do chat e os
  cards continuam opacos, e um véu translúcido garante a leitura.
- Clima do céu (`SkyWeatherMode` em `InterfaceSettings`, escolha em
  Configurações > Aparência > "Céu e clima"): Automático (pelo horário),
  Limpo, Nublado (nuvens à deriva escurecendo o céu) e Chuva (gotas caindo
  e céu escurecido). O modo Automático segue só o horário: o app NÃO tem
  permissão de localização e não finge saber se está chovendo de verdade;
  Chuva/Nublado são modos manuais reais.
- Textos novos `halis_sky_*` em inglês (`values`) e português brasileiro
  (`values-pt-rBR`); os demais locales usam o inglês como fallback.
- Ícone do launcher novo: pôr do sol (sol baixo sobre colinas, lua
  crescente e estrelas) sobre fundo azul-noite `#1B2A4A`
  (`ic_launcher_foreground.xml` / `ic_launcher_monochrome.xml` novos,
  `ic_launcher_background` alterado em `colors.xml`).
- Versão: `versionCode 19 -> 20`, `versionName 0.9.9-aris4 -> 1.0.0-halis1`.
- Testes: `SkyModelsTest` (fases pela hora, resolução do clima, trajetórias
  do sol e da lua) roda em `./gradlew testDebugUnitTest` antes do build.
- Workflow `.github/workflows/halis-build.yml` (branches `halis`).

O que NÃO mudou:

- `LICENSE` GPL-3.0 byte a byte idêntica à do upstream (blob
  `f288702d2fa16d3cdf0035b15a9fcbc552cd88e7`).
- `applicationId`/namespace continuam `dev.huecoder.md3agent` (identidade
  interna herdada do MD3-Agent/Aris); minSdk 29, targetSdk 36, arm64-v8a.
  Como o APK de teste é assinado com certificado debug novo a cada build
  do GitHub Actions, instalar sobre o Aris anterior pode exigir desinstalar
  antes (assinante diferente) e os dados não migram automaticamente.
- Nenhuma chave de API, conta ou crédito vem embutido: provedor, modelo e
  chave são configurados no próprio aparelho, por um adulto. O computador
  virtual só funciona com chave E2B/Instabox configurada no aparelho.

Ver `ARIS_NOTICE.md` para o histórico completo das mudanças Aris sobre o
MD3-Agent, e `HALIS.md` para um resumo em português desta versão.
