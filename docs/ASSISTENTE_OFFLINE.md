# Assistente offline gratuito

O MASTER RESPONDE passa a incluir um motor local de respostas por regras e intenções. Ele não chama serviços externos, não exige chave/API e funciona sem internet.

## Ativação

O recurso fica desativado por padrão para não alterar o atendimento existente. Para ativá-lo, grave a preferência `offline_assistant_enabled=true` no arquivo de preferências `master_responde`.

## Respostas personalizadas

Grave um array JSON na preferência `offline_assistant_rules`. Cada item aceita:

```json
[
  {
    "enabled": true,
    "keywords": "preço;valor;quanto custa",
    "reply": "Qual produto ou serviço você deseja consultar?"
  },
  {
    "enabled": true,
    "keywords": "entrega;frete",
    "reply": "Informe seu bairro para verificarmos a entrega."
  }
]
```

Palavras-chave são separadas por ponto e vírgula, vírgula ou quebra de linha. A regra com maior correspondência vence. As regras personalizadas são avaliadas antes das respostas genéricas locais.

## Limitações importantes

Este módulo é um assistente determinístico, não um modelo generativo. Ele não inventa preços, horários, endereços ou condições comerciais. Se não reconhecer a intenção, não envia resposta automática. As respostas genéricas de horário, endereço e pagamento orientam o cliente a confirmar com a equipe.

Os fluxos especiais de revendedores, testes e regras cadastradas continuam tendo prioridade. O recurso atende conversas privadas; não responde automaticamente em grupos.


## Painel do aplicativo

A tela **Assistente Offline** fica no menu Módulos. Nela é possível ativar o recurso, adicionar/editar/excluir respostas e cadastrar informações comerciais. Os campos comerciais podem ser usados nas respostas com estes marcadores:

- `{EMPRESA}` — nome da empresa
- `{ENDERECO}` — endereço
- `{HORARIO}` — horário de atendimento
- `{PAGAMENTO}` — formas de pagamento
- `{ENTREGA}` — informações de entrega/frete

Exemplo de resposta: `Olá! Você está falando com {EMPRESA}. Nosso endereço é {ENDERECO} e atendemos {HORARIO}.`
