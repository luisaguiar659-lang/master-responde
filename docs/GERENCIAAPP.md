# Painel GerenciaApp dentro do aplicativo

O master-responde abre o painel GerenciaApp (IBO New) dentro do próprio
aplicativo, sem precisar sair para o navegador.

- Endereço: https://gerenciaapp.top/login
- Acesso: menu principal > **Módulos > Painel GerenciaApp**

## Login salvo

1. Abra **Painel GerenciaApp**.
2. Toque em **LOGIN SALVO**.
3. Informe usuário e senha do painel.
4. Deixe marcada a opção de entrar automaticamente, se quiser.
5. Toque em **SALVAR**.

O acesso é guardado criptografado no aparelho pelo `SecureStore`, o mesmo
mecanismo já usado para os outros painéis. A senha não fica em texto puro, não
é enviada para nenhum outro lugar e não entra em backup do aplicativo.

Ao abrir o painel, se a sessão tiver expirado e a tela de login aparecer, o
aplicativo preenche o acesso salvo e envia o login. Se o painel pedir captcha
ou outra verificação, o preenchimento para e a verificação é resolvida
manualmente na tela.

Para apagar o acesso, abra **LOGIN SALVO** e toque em **APAGAR LOGIN**. Isso
remove as credenciais salvas e os cookies da sessão do painel.

## Comportamento

- A sessão do painel é mantida por cookies, como nos outros painéis.
- Links para fora de `gerenciaapp.top` abrem no navegador do aparelho.
- Erro de certificado interrompe o carregamento sem enviar dados.
- O botão voltar navega no histórico do painel antes de sair da tela.
- Upload de arquivo pelo painel usa o seletor de arquivos do Android.

## Limites desta primeira versão

Esta versão é o painel dentro do aplicativo com login salvo. Ela não faz
automação de ativação nem edição de M3U sozinha; isso pode ser uma etapa
seguinte, reaproveitando a sessão aberta aqui.
