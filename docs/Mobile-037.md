# Mobile 037 — atualização pública pelo GitHub Releases

Versão pública: **1.0.1**; Android `versionCode=2`. A versão de desenvolvimento continua sendo 037.

- Consulta `https://api.github.com/repos/rickson173/FocusFlow-Mobile/releases/latest` sem token, em uma thread separada, com timeout e limite de resposta.
- Verifica ao abrir e aproximadamente a cada 30 minutos enquanto a tela do aplicativo está ativa. Adia avisos automáticos durante sessões de foco, pareamento e manutenção. Em **Configurações > Atualizações > Verificar atualizações**, o usuário pode consultar manualmente.
- Compara versões numericamente, aceita tags estáveis `v1.0.2` ou `1.0.2`, ignora rascunhos e pré-releases e só oferece o APK público oficial de versão superior. Links fora do caminho exato do repositório no GitHub são rejeitados.
- Mostra versões, notas e opções de baixar pelo navegador ou lembrar mais tarde. Sem instalação silenciosa e sem permissões novas: o Android solicita confirmação da instalação. Falhas de rede não bloqueiam o aplicativo.
- A versão instalada é lida do PackageManager. O identificador `io.github.rickson173.focusflow.mobile` não mudou. O BAT de atualização de desenvolvimento não foi alterado.

## Publicar uma nova versão

1. Em `app/build.gradle.kts`, atualize `versionName` para `1.0.2` e `versionCode` para 3 (sempre crescente), ou valores superiores.
2. Gere e teste um APK de release assinado no Android Studio. Use a mesma chave de assinatura de produção em todas as futuras releases. A assinatura debug usada no desenvolvimento pode ser diferente: não a confunda com a chave de produção nem distribua o APK de debug como release final.
3. Renomeie o APK de release assinado para `FocusFlow-Mobile-1.0.2.apk`.
4. Em https://github.com/rickson173/FocusFlow-Mobile/releases, crie uma release com tag `v1.0.2`, notas e o APK de mesmo número. Publique como release estável e marque como latest. Não publique `FocusFlow-Mobile-update-*.zip` como APK público.
5. Em uma instalação anterior com a mesma assinatura (1.0.1), consulte Configurações > Atualizações. Deve oferecer 1.0.2. Baixe pelo botão, abra o APK no navegador/gerenciador de arquivos e confirme a instalação sobre a versão atual. Não desinstale o aplicativo anterior. O Android exige o mesmo identificador e assinatura e um versionCode compatível/crescente para atualizar sem apagar os dados. Autorize a instalação pelo navegador se for solicitado. Faça backup antes de atualizar.
6. Abra 1.0.2 e verifique novamente: não deve oferecer a própria versão.

## Testes

`ReleaseSupportSelfTest.java`: 22 assertions com fixtures locais para comparação de versões, seleção de APK/ZIP, rascunho/pré-release, ausência de asset e validação de URL. Executar com `java -ea` após compilar o teste e `ReleaseSupport.java`.

Validados neste pacote: lógica pura em Java 11, sintaxe dos Java alterados e integridade do ZIP. Necessário validar ainda: build Gradle, interface no Android, assinatura, instalação e uma release real do GitHub. Não foi publicada nenhuma release externa. A funcionalidade não envia push quando o aplicativo está completamente fechado.
