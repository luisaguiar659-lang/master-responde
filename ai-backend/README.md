# MASTER RESPONDE — backend de IA

Backend pequeno para o app Android chamar a OpenAI sem colocar a chave da OpenAI dentro do APK.

## Requisitos
- Node.js 20 ou superior.
- Chave da OpenAI com faturamento/créditos habilitados.
- Um token próprio para autenticar o aplicativo.

## Instalação no Termux
```sh
pkg update && pkg upgrade
pkg install nodejs-lts
mkdir -p ~/master-responde-ai
```
Copie os arquivos desta pasta para `~/master-responde-ai`, depois:
```sh
cd ~/master-responde-ai
cp .env.example .env
nano .env
```
Preencha `OPENAI_API_KEY` e `MASTER_APP_TOKEN`. Gere o token do app com:
```sh
openssl rand -hex 32
```
Nunca envie a chave da OpenAI ou o token por WhatsApp, GitHub ou conversa. Não faça commit do arquivo `.env`.

Inicie (carregando as variáveis do arquivo):
```sh
set -a; . ./.env; set +a
npm start
```

O serviço escuta em `127.0.0.1:8787`. Configure o Cloudflare Tunnel para encaminhar o hostname HTTPS escolhido para `http://127.0.0.1:8787`. Não exponha a porta 8787 diretamente na internet.

## Endpoints
- `GET /health`: status do serviço.
- `POST /v1/assistant/reply`: requer o cabeçalho `X-Master-Token`.

Corpo:
```json
{"message":"Olá, quais são os planos?","history":[{"role":"user","content":"Oi"},{"role":"assistant","content":"Olá! Como posso ajudar?"}]}
```

Resposta:
```json
{"reply":"Olá! Posso ajudar. Qual plano você deseja conhecer?","model":"gpt-4.1-mini"}
```

O backend limita o tamanho das mensagens e o número de requisições por minuto. O histórico enviado é limitado às últimas 12 mensagens. A conversa não é armazenada por este backend e a chamada à API usa `store:false`.

## Integração Android
O app deverá guardar apenas a URL HTTPS do backend e o `MASTER_APP_TOKEN` (idealmente em armazenamento seguro do Android). A chave `OPENAI_API_KEY` permanece somente neste servidor.
