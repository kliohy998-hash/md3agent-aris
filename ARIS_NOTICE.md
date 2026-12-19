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
