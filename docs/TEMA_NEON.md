# Tema Master Play Neon + Ferramentas de Regras

Redesign completo do aplicativo no modelo da arte do robô Master Play:
fundo preto, verde neon, detalhes dourados, cabeçalho hero com o robô,
selo **BOT ATIVO/PAUSADO**, cartões de vidro escuro com borda verde,
atalhos em grade e barra inferior flutuante em pílula.

## O que mudou

- `NeonUi` virou o design system do app (paleta, hero, cartões de vidro,
  botões em pílula, selos de status, títulos de seção, diálogos).
- Todas as 19 telas usam o novo visual: Dashboard/menu lateral, Regras,
  Revendas, Mensagens e Tempos, Grupos, Categorias, Atendimentos,
  Relatórios, Monitoramento, Histórico, Simulador, Backup, Diagnóstico,
  Configurações, Painel Sigma, MasterFlix, STV+, Gatilhos STV+ e
  GerenciaApp (moldura neon ao redor da WebView).
- Dashboard fiel à prévia aprovada: robô Master Play correto (preto/prata,
  olhos verde neon, trono dourado, apontando; recorte em
  `app/icon/master_play_hero.png.b64`), coroa + MASTER prata / RESPONDE
  verde neon grande, selo BOT ATIVO, fundo predominantemente preto,
  status do sistema em linhas (ícone circular + nome + subtexto + pílula
  Online/Ativa/Salvo + chevron), atalhos rápidos 3×2 (Regras, Revendas,
  Mensagens, Grupos, GerenciaApp, Relatórios) e barra inferior flutuante
  acima da navegação do Android (insets respeitados). Ajuste fino pós-teste:
  o recorte do robô não mostra texto cortado (fade para o preto nas bordas)
  e hero/status/atalhos foram compactados para os seis atalhos caberem
  inteiros na primeira tela.
- Novo ícone do aplicativo a partir da arte aprovada (robô com coroa
  dourada e balão de conversa com play): adaptive icon em
  `mipmap-anydpi-v26/ic_launcher_neon.xml`; os PNGs são gerados no build
  a partir de `app/icon/*.png.b64` pela tarefa `decodeLauncherIcon`.

## Ferramentas em Regras

Botão **FERRAMENTAS** na tela de Regras:

- Buscar regra pelo gatilho ou pela resposta (com limpar busca).
- Filtrar **TODAS / ATIVAS / PAUSADAS** pelos chips acima da lista.
- Ativar todas / desativar todas, com confirmação.
- Exportar regras: salvar arquivo de backup `.json` ou compartilhar.
- Importar regras de um backup, com validação; você escolhe
  **ADICIONAR** às atuais ou **SUBSTITUIR** (com confirmação).
- Detectar duplicadas e conflitos: mesmo gatilho, sinônimo repetido
  entre regras ativas, regra `*` fora do fim e regra sem resposta.

O formato salvo das regras não mudou: backups antigos continuam válidos.

## O que NÃO foi tocado

Motores e gatilhos (`RuleEngine`, `RuleMatcher`, serviço de notificações),
automações dos painéis MasterFlix/STV+/GerenciaApp, credenciais, sessões,
preferências e navegação. Só a camada visual e as ferramentas de Regras.

## Como testar

1. Instale o APK gerado pelo PR.
2. Confira o novo ícone na tela inicial.
3. Abra o app: hero, status em linhas, grade de atalhos e barra inferior.
4. Passe pelas telas do menu e confira o cabeçalho hero com o robô.
5. Em **Regras > FERRAMENTAS**: busque, filtre, exporte o backup,
   importe de volta (adicionar e substituir) e rode o detector.
