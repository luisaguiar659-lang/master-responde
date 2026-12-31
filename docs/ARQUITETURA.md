# Arquitetura — Master Responde

Documento de visão geral. Ele descreve o funcionamento atual sem alterar nenhum motor ou gatilho.

## Objetivo

Responder mensagens do WhatsApp Business de forma automática, seguindo regras configuradas no aplicativo, e apoiar rotinas de atendimento ligadas aos painéis usados na operação.

## Fluxo geral de resposta

1. **Entrada** — o aplicativo observa as notificações de mensagens recebidas no aparelho.
2. **Identificação** — a mensagem é associada ao contato/conversa e ao contexto disponível na notificação.
3. **Regras e gatilhos** — o motor de regras decide se aquela mensagem deve receber resposta automática e qual resposta se aplica, respeitando categorias, horários e proteções contra respostas repetidas ou em eco.
4. **Resposta** — quando uma regra casa, a resposta é enviada pelo mecanismo de resposta da própria notificação.
5. **Registro** — o atendimento fica disponível para acompanhamento, relatórios e follow-up dentro do app.

## Áreas do sistema

- **Motor de notificações e resposta** — escuta das mensagens e envio da resposta automática. É a parte mais sensível do app: qualquer mudança aqui pode parar o atendimento.
- **Motor de regras** — regras, categorias e gatilhos que decidem quando e o que responder.
- **Automações de painéis** — rotinas em WebView ligadas aos painéis da operação (Masterflix/STV+).
- **Dados e segurança** — configurações, backup e credenciais guardadas no aparelho. Credenciais e chaves nunca vão para o repositório.
- **Build e distribuição** — Gradle na raiz e em `app/`, com workflows do GitHub Actions em `.github/workflows/` gerando o APK.

## Estrutura do repositório

- `app/` — aplicativo Android
- `patches/` — histórico de patches; manter como está até uma revisão própria, porque workflows podem referenciar arquivos daqui
- `.github/workflows/` — automações de build
- `docs/` — documentação

## Princípios para evoluir sem quebrar

1. Organização e documentação em commits separados de mudança de comportamento.
2. Não mover nem renomear arquivos dos motores junto com outras mudanças.
3. Antes de mexer em regra, gatilho ou resposta, registrar o comportamento atual esperado.
4. Toda mudança de comportamento deve ser testável no aparelho antes de virar versão de distribuição.
