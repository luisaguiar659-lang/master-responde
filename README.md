# Master Responde

Aplicativo Android em Java para resposta automática de mensagens do WhatsApp Business, com regras de resposta e automações de atendimento.

## Estado atual

- Versão do app: `2.1.6` (`versionCode 1020`)
- `applicationId`: `com.masterresponde.app`
- `minSdk`: 26
- `targetSdk` / `compileSdk`: 35
- Java: 17
- Android Gradle Plugin: 8.6.1

## Estrutura do repositório

- `app/` — código do aplicativo Android (`app/src/`) e `app/build.gradle`
- `build.gradle`, `settings.gradle`, `gradle.properties` — configuração Gradle da raiz
- `.github/workflows/` — automações do GitHub Actions, incluindo a geração do APK
- `patches/` — histórico de patches aplicados ao projeto; não apagar nem mover sem revisar os workflows que podem referenciar arquivos daqui
- `docs/` — documentação do projeto

## Como compilar

Este repositório ainda não inclui o Gradle Wrapper (`gradlew`), então compilar localmente depende do Android Studio ou de um Gradle compatível instalado na máquina.

1. Abra a raiz do projeto no Android Studio.
2. Aguarde a sincronização do Gradle.
3. Compile a variante desejada (`debug` para teste ou `release` para distribuição).

A assinatura da variante `release` é configurada por variáveis de ambiente, sem chave no repositório:

- `ANDROID_KEYSTORE_PATH`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Nunca envie keystore, senha ou token para o repositório.

## Documentação

- [Arquitetura](docs/ARQUITETURA.md) — visão geral dos motores, gatilhos e fluxo de resposta

## Regra de manutenção

Motores e gatilhos que já estão funcionando não devem ser alterados junto com mudanças de organização ou documentação. Mudanças de comportamento devem ir em commits e branches separados, para facilitar revisão e reversão.
