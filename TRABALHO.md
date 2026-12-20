# Aris Trabalho — a partir do Aris (MD3-Agent) aris4

Base real, sem troca: fork `kliohy998-hash/md3agent-aris`, branch `aris`,
HEAD `a459a6e00e0d0f4b4c81468a6d126b8c7f0aa346` (Aris 0.9.9-aris4), cuja
linhagem é o MD3-Agent upstream `huecoder/MD3-Agent` commit
`5a506dacbdbe69c44113afcacbddc4e5c25d7d86`, sob GPL-3.0. A `LICENSE` GPL-3.0,
o `ARIS_NOTICE.md`, `THIRD_PARTY.md` e os créditos upstream foram preservados.

O que muda nesta branch `trabalho` (só isto):

- Rótulo visível do app: `Aris` -> `Aris Trabalho` (`app_name` nos recursos
  padrão e zh; aparelhos pt-BR usam o recurso padrão).
- Versão: `versionCode 19 -> 20`, `versionName 0.9.9-aris4 -> 1.0.0-trabalho.1`
  (bump, sem downgrade).
- Workflow `aris-build.yml` também dispara na branch `trabalho` e o artefato
  sobe como `aris-trabalho-apk`.
- Este arquivo `TRABALHO.md`.

O que NÃO muda: package/applicationId e namespace continuam
`dev.huecoder.md3agent`; código, funções, permissões e ícone são os da
aris4/upstream (agentes pessoais com chat próprio salvo por agente, chat em
grupo sequencial real, painel do agente, lembretes persistentes, retry 503
em PT-BR e computador virtual E2B/Instabox por agente com chave só do
aparelho). Nenhuma chave, conta ou crédito embutido; nenhum arquivo foi
adicionado só para aumentar o tamanho do APK — o peso final é o do build
debug arm64 padrão deste projeto (dex Kotlin + Chaquopy/Python + resources
e bibliotecas reais), reportado com a quebra na prova de entrega.
