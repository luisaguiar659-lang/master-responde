# Backend paggOne — MASTER RESPONDE

Serviço Node.js sem dependências de runtime, preparado para Render.

## O que esta etapa faz
- Health check: `GET /health`.
- Criar PIX: `POST /api/pix`.
- Consultar PIX: `GET /api/pix/:id`.
- Validar assinatura HMAC-SHA256 versionada v1: `POST /webhooks/paggone`.
- Persistir cobranças e eventos recebidos no Supabase.
- Deduplicar eventos pelo ID do provedor; se o ID não vier no corpo, usar hash SHA-256 do corpo recebido.
- Manter o token do provedor e a chave service_role somente no servidor.

## Limitações antes de produção
O webhook valida a assinatura e grava o evento bruto no Supabase com chave única para deduplicação. Ainda não atualiza o status financeiro nem dispara fluxos. Antes disso, precisamos confirmar o formato oficial dos eventos paggOne e definir o vínculo confiável entre pagamento, cliente e fluxo.

A chave `MASTER_RESPONDE_API_KEY` é uma proteção inicial de teste; não pode ser embutida permanentemente no APK porque segredos em aplicativos Android podem ser extraídos. A autenticação final deve usar sessão/token individual de usuário ou dispositivo com renovação e revogação.

## Configuração do Supabase
1. Crie um projeto Supabase.
2. Abra o SQL Editor e execute o arquivo `supabase/schema.sql` deste repositório.
3. Copie a Project URL e a chave `service_role`.
4. Cadastre `SUPABASE_URL` e `SUPABASE_SERVICE_ROLE_KEY` como variáveis secretas no Render.
5. Nunca coloque a chave `service_role` no APK, no navegador ou no GitHub.

As tabelas criadas são `paggone_payments` e `paggone_webhook_events`. O acesso público fica bloqueado por RLS; somente o backend deve usar a chave service_role.

## Variáveis do Render
- `PAGGPAY_BASE_URL`: sandbox por padrão (`https://sandbox-api.paggpay.com/v1`).
- `PAGGPAY_API_KEY`: token Bearer da paggOne.
- `MASTER_RESPONDE_API_KEY`: chave temporária para chamadas de teste.
- `PAGGPAY_WEBHOOK_SIGNING_SECRET`: signing secret do endpoint webhook criado no painel paggOne.
- `PAGGPAY_WEBHOOK_URL`: URL pública terminando em `/webhooks/paggone`.
- `SUPABASE_URL`: URL do projeto Supabase.
- `SUPABASE_SERVICE_ROLE_KEY`: chave service_role do projeto, somente no Render.

Não grave tokens ou segredos no GitHub.

## Criar cobrança PIX
`POST /api/pix`, com cabeçalho `X-Master-Api-Key` e JSON:
```json
{"value":1500,"reference_id":"teste-001","description":"Teste MASTER RESPONDE"}
```
O valor é em centavos. A resposta contém os dados retornados pela paggOne.

## Consultar PIX
`GET /api/pix/{id}`, com `X-Master-Api-Key`.

## Deploy
Crie um Web Service no Render ligado à branch `feat/paggone-render-backend`. Root Directory: `backend/paggone`; Runtime: Node; Build: `npm install`; Start: `npm start`; plano Free. Configure as variáveis secretas no painel. O `render.yaml` também pode ser usado como Blueprint.

Render Free e Supabase Free têm limites e condições de uso/pausa. Confira os limites vigentes nos painéis antes de depender deles em produção. Use somente sandbox até concluir testes ponta a ponta, autenticação robusta e validação do contrato real da paggOne.
