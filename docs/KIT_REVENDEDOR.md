# Kit de apps e material para revendedor

Modelos prontos de regra para o revendedor pedir aplicativos, códigos de
instalação e material de divulgação pelo WhatsApp, sem depender de atendimento
manual.

## Como ativar

1. Abra o aplicativo e entre em **Regras**.
2. Toque em **MODELOS PRONTOS**.
3. Marque os modelos do kit:
   - Kit de apps (revendedor)
   - App MasterFlix IBO PRO
   - App MasterFlix Ultimate
   - App S.A Player
   - Apps para Smart TV
   - Material do revendedor
4. Toque em **ADICIONAR**.
5. Abra a regra **Material do revendedor** e troque
   `COLE-AQUI-O-LINK-DO-MATERIAL` pelo link real do material de divulgação.
6. Teste em **TESTAR UMA MENSAGEM** com frases como:
   - `kit de apps`
   - `código do ibo`
   - `ultimate`
   - `app para smart tv lg`
   - `material`

Não adicione os mesmos modelos duas vezes: cada adição cria regras novas e o
revendedor pode receber respostas duplicadas.

## O que o revendedor recebe

- Menu com os aplicativos principais, códigos Downloader e NTDown e o link da
  lojinha oficial: https://lojinhamasterflix.lovable.app/
- Resposta específica quando pede um aplicativo pelo nome.
- Lista de aplicativos parceiros para Smart TV.
- Link do material de divulgação configurado na regra.

Códigos conferidos na lojinha em 31/12/2026:

| Aplicativo | Downloader | NTDown |
| --- | --- | --- |
| MasterFlix IBO PRO | 4604769 | 17876 |
| MasterFlix Ultimate | 1506819 | 14533 |
| S.A Player | 8083076 | 71895 |

## Manutenção

Quando um código mudar na lojinha, atualize o texto da regra correspondente
em **Regras** e também o modelo em `RulesActivity.java`, para instalações
novas já nascerem com o código certo.

As regras do kit usam cooldown de 10 minutos (30 minutos para material) para
não repetir a mesma resposta em sequência para o mesmo revendedor.
