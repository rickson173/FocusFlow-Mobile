# FocusFlow Mobile 006 — Pareamento

Pré-requisitos: Mobile 005 corrigido e Desktop 082. O BAT deve aplicar este ZIP somente no Android. Não altera Gradle, dados de produtividade, nem banco SQLite.

## Dependência da câmera

Em `app/build.gradle.kts`, dentro de `dependencies { ... }`, acrescente:

    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

Se usar Groovy (`app/build.gradle`), use `implementation 'com.journeyapps:zxing-android-embedded:4.3.0'`. O projeto precisa do repositório mavenCentral() (normalmente já existe). Sincronize Gradle e execute o app. O leitor é executado dentro do próprio aplicativo via CaptureActivity da biblioteca; não usa app externo. Sem a biblioteca, a tela oferece entrada manual do conteúdo do QR. Não use scanners online nem compartilhe convites. A dependência é opcional para compilar o código Java, mas necessária para o leitor integrado. Em builds minificados verifique as regras de preservação do CaptureActivity e teste o leitor.

## Testar

1. PC e celular na mesma rede privada; no PC, abra Configurações > Dispositivos e sincronização > Conectar por QR Code. Se solicitado, escolha o IPv4 da rede usada pelo celular, não o da VPN.
2. Mobile: Ajustes > Dispositivos e sincronização > Escanear QR Code. Autorize câmera, rede local se solicitada e confirme o computador.
3. Depois de autorizado, feche o diálogo no PC e clique Ativar rede local. No celular, toque Testar conexão. O endereço/porta de pareamento podem mudar, então a descoberta usa UDP 43987 e valida o certificado via TLS.
4. Reabra o mobile e teste de novo: a credencial deve persistir. Revogar no PC deve impedir nova autenticação. Esquecer no mobile apaga apenas o cadastro local; revogue no PC antes de parear novamente.
5. Se o ACK se perder, preserve o cadastro pendente, ative a rede no PC se ele já tiver autorizado e teste a conexão usando o mesmo token. Se não autorizado, gere novo QR para o mesmo PC. Não exclua o banco nem altere o UUID para contornar falha.

A rede do Desktop 082 inicia desativada; firewall Windows pode exigir permissão para rede privada. O pareamento usa porta TCP dinâmica. O UDP apenas descobre candidatos; os dados de autorização passam por TLS com impressão digital SHA-256 do certificado do QR. O token é persistido antes do envio em preferências criptografadas AES-GCM com chave Android Keystore. Após confirmar, o convite não é mantido. O PC é quem controla a expiração do convite. O aplicativo aceita um PC por vez. O horário do aparelho ainda precisa estar correto para a validade TLS.

Nesta etapa há somente pareamento, recuperação de confirmação e teste manual de conectividade. Não há troca de eventos, aplicação automática, sincronização do timer, execução em segundo plano ou lista de conflitos. O Android 17+ com target 37+ solicita permissão de rede local; o manifesto inclui a declaração para suportar esse target sem alterar o Gradle. O scanner integrado e o Keystore devem ser testados no dispositivo.

## Validação

Compilação do cliente portátil com `javac --release 8`; 17 verificações de integração JVM com SyncServer, PairingRegistry e LanDiscovery do Desktop 082 (incluindo TLS, UUID, convite cancelado, revogação e broadcast real). Parsing de sintaxe das classes Android e XML do manifesto. Sem Android SDK neste ambiente, não foi possível compilar APK, resolver a biblioteca ZXing nem testar câmera/Keystore. O teste de integração JVM foi incluído como arquivo de texto para não adicionar dependências desktop aos testes Android.
