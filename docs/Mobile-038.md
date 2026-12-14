# Mobile 038 - GitHub Actions para APKs assinados

O BAT e o identificador `io.github.rickson173.focusflow.mobile` nao mudam. O build local debug continua 1.0.1 / versionCode 2. Somente o build publico CI recebe a versao solicitada, com versionCode crescente: major*1000000 + minor*1000 + patch. Exemplos: 1.0.1 = 1000001; 1.0.2 = 1000002. Se ja existir um APK publico com codigo maior ou esquema diferente, revise isso antes de publicar.

## Ativacao unica

O BAT nao aceita `.github/`, entao o modelo vem em `docs/Release-Mobile.yml`. No PowerShell, dentro de `C:\Dev\Projetos\FocusFlow-Mobile`:

```powershell
New-Item -ItemType Directory -Force .github\workflows | Out-Null; Copy-Item docs\Release-Mobile.yml .github\workflows\release.yml -Force
```

Revise e faca commit do workflow, do modelo, deste documento e de `app/build.gradle.kts`; envie para main.

## Chave permanente de distribuicao

Se ja houve distribuicao de APK, reutilize a MESMA chave de assinatura da distribuicao anterior. Nao crie outra para substituir uma chave existente. Se ainda nao houve distribuicao, crie uma chave exclusiva de release (nao use a chave debug). Guarde a keystore e as senhas em backup seguro fora do repositorio. Exemplo, somente para primeira chave nova, usando o keytool do JDK:

```powershell
keytool -genkeypair -v -keystore "$env:USERPROFILE\Documents\FocusFlow-release.jks" -storetype JKS -alias focusflow -keyalg RSA -keysize 2048 -validity 10000
```

Em https://github.com/rickson173/FocusFlow-Mobile/settings/secrets/actions, crie os Repository secrets: `ANDROID_KEYSTORE_BASE64` (arquivo .jks em Base64, nao caminho), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Nunca cole essas informacoes em chats, arquivos de codigo, commits ou logs.

Para copiar o Base64 localmente para o campo do GitHub (ajuste o caminho se reutilizar outra chave):

```powershell
Set-Clipboard -Value ([Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\Documents\FocusFlow-release.jks")))
```

Cole apenas no secret correspondente e limpe a area de transferencia (`Set-Clipboard -Value ''`). Base64 nao e criptografia. O GitHub armazena os secrets protegidos; a keystore original permanece com voce.

Para impedir troca acidental da chave, use `keytool -list -v -keystore <caminho> -alias <alias>` e copie o fingerprint SHA256 do certificado (publico, nao a chave). Em Settings > Secrets and variables > Actions > Variables, crie a variavel de repositorio `ANDROID_CERT_SHA256` com esse fingerprint (com ou sem dois-pontos). E obrigatorio configura-lo antes de enviar uma tag publica; no teste manual e opcional.

## Primeiro teste (nao publica)

Abra https://github.com/rickson173/FocusFlow-Mobile/actions. Execute **FocusFlow Mobile - Release Android**, Run workflow, main, versao 1.0.1. Usa JDK 25 conforme toolchain Gradle, SDK 37 conforme projeto, testes unitarios, 22 assertions do gerenciador de atualizacoes, assinatura, `apksigner verify` e conferencia de package/versionName/versionCode. O runner precisa disponibilizar o SDK 37 e as dependencias exatas (AGP 9.5.3, Gradle 9.6.0). Se indisponiveis, o build falha em vez de trocar SDK ou dependencias silenciosamente.

Baixe o artefato `focusflow-android-1.0.1`, extraia o APK e teste em um dispositivo/emulador separado. O APK debug ja instalado pelo BAT tem outra assinatura; o Android nao permite atualiza-lo com uma chave diferente. Nao desinstale seu aplicativo atual sem backup. Use a mesma chave de release para a baseline 1.0.1 e todas as futuras releases.

## Release publica

Depois de validar a baseline, envie a tag `v1.0.2` do commit aprovado. A CI gera `FocusFlow-Mobile-1.0.2.apk`, valida assinatura, certificado e versoes, calcula SHA256 e cria um rascunho. Revise e teste antes de publicar como release estavel/latest. A consulta do aplicativo ignora rascunhos. O download abre no navegador, e o Android pede confirmacao para instalar. Nao publique um APK debug nem use o ZIP de desenvolvimento como asset publico.

## Validacao

Workflow e configuracao de assinatura preparados; build completo, disponibilidade do SDK no runner e instalacao assinada ainda precisam ser testados. Nenhum secret, chave ou release foi criado nesta entrega.
