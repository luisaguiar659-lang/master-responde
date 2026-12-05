# Backend paggOne — MASTER RESPONDE

Serviço Node.js sem dependências de runtime, preparado para Render.

## O que esta primeira etapa faz
- Health check: GET /health.
- Criar PIX: POST /api/pix.
- Consultar PIX: GET /api/pix/:id.
- Validar assinatura HMAC-SHA256 versionada v1: POST /webhooks/paggone.
- Manter o token do provedor somente no servidor.\n- Persistir cobranças e eventos de webhook no Supabase (quando configurado).\n- Deduplicar eventos pelo ID do provedor; se não houver ID, usar hash SHA-256 do corpo recebido.

## Limitações antes de produção
O webhook valida a assinatura e grava o evento bruto no Supabase com chave única para deduplicação. Nesta etapa ele ainda não atualiza o status financeiro nem dispara fluxos: precisamos confirmar o formato oficial dos eventos paggOne e definir o vínculo confiável entre pagamento, cliente e fluxo. A chave MASTER_RESPONDE_API_KEY é uma proteção inicial de teste; não pode ser embutida permanentemente no APK porque segredos em aplicativos Android podem ser extraídos. A autenticação final deve usar sessão/token individual de usuário ou dispositivo com renovação/revogação.

## Variáveis do Render
- PAGGPAY_BASE_URL: sandbox por padrão (https://sandbox-api.paggpay.com/v1).
- PAGGPAY_API_KEY: token Bearer da paggOne.
- MASTER_RESPONDE_API_KEY: chave temporária para chamadas de teste.
- PAGGPAY_WEBHOOK_SIGNING_SECRET: signing secret do endpoint webhook criado no painel paggOne.
- PAGGPAY_WEBHOOK_URL: URL pública terminando em /webhooks/paggone.\n- SUPABASE_URL: URL do projeto Supabase.\n- SUPABASE_SERVICE_ROLE_KEY: chave service_role do projeto; somente no Render, nunca no APK ou GitHub.

Não grave tokens ou segredos no GitHub. No Supabase, execute uma vez o SQL de `supabase/schema.sql` no SQL Editor para criar as tabelas. Mantenha a chave service_role exclusivamente no backend.

## Criar cobrança PIX
POST /api/pix, com cabeçalho X-Master-Api-Key e JSON:
{"value":1500,"reference_id":"teste-001","description":"Teste MASTER RESPONDE"}
O valor é em centavos. A resposta contém os dados retornados pela paggOne.

## Consultar PIX
GET /api/pix/{id}, com X-Master-Api-Key.

## Deploy
Crie um Web Service no Render ligado à branch feat/paggone-render-backend. Root Directory: backend/paggone; Runtime: Node; Build: npm install; Start: npm start; plano Free. Configure as variáveis secretas no painel. O render.yaml também pode ser usado como Blueprint.

O serviço gratuito pode suspender por inatividade. O Supabase Free também tem limites e condições de pausa/uso; confira os limites vigentes no painel antes de depender dele em produção. Não use esta etapa para pagamentos reais ou disparo financeiro automatizado até incluir banco persistente, deduplicação de webhooks, autenticação robusta e testes completos.
