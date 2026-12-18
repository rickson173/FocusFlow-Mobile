# FocusFlow Mobile — BUILD 062 / Release candidate

Requer o BUILD 061. Etapa 18/18 do roteiro de evolução do Mobile. Este ZIP é um update de fontes para o Auto Updater, não um APK público assinado. Sem alteração de versionCode/versionName pública, identificador, esquema de banco, protocolo, chave ou dependências Gradle.

## Alterações

- Uma release Mobile só é oferecida ao usuário quando contém o APK oficial e seu SHA256SUMS.txt em caminhos confiáveis. A instalação continua exigindo validação do hash, package, versão superior e certificado oficial. Rascunhos/pré-releases seguem ignorados.
- A versão DEV agora aparece corretamente na página Sobre (o sufixo -DEV não é confundido com uma versão pública inválida).
- Substituição das poucas chamadas Set.of em código de produção por alternativas compatíveis com versões Android antigas, sem modificar as regras de validação.
- Executor de regressões portátil: `java docs/FocusFlowSelfTests.java`. Compila os módulos Java puros com --release 11 e executa todos os programas de teste com -ea, tempo limite e falha não-zero. Não requer SDK Android. A CI executa o executor antes de assinar o APK; não substitui os testes Gradle.
- CI verifica se o SHA256 público do certificado do APK corresponde ao certificado fixado em ApkUpdates.java inclusive em builds manuais; o fingerprint de repositório, se fornecido, também deve corresponder. Para tags públicas, a variável ANDROID_CERT_SHA256 continua obrigatória. A chave, senha e secrets existentes não são alterados.
- README e documentação de release atualizados; a cópia docs/Release-Mobile.yml é idêntica à .github/workflows/release.yml.

## Gate de testes locais (Windows)

Na raiz do projeto, com JDK completo compatível com a configuração existente e Android SDK 36:

```powershell
java docs/FocusFlowSelfTests.java
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

O Auto Updater 4.8.6 bloqueia .github/. Copie manualmente a configuração antes de commit:

```powershell
New-Item -ItemType Directory -Force .github\workflows | Out-Null
Copy-Item docs\Release-Mobile.yml .github\workflows\release.yml -Force
```

Não continue para uma release se algum teste falhar. O APK DEV não é a versão pública; não desinstale uma instalação com dados para trocar de assinatura.

## Checklist em dispositivo (dados de teste ou backup prévio)

- [ ] Atualizar o aplicativo DEV sem apagar dados e verificar o cabeçalho 062.
- [ ] Abrir em tela pequena, tema claro/escuro e idiomas português/inglês; conferir navegação ao voltar e rotacionar.
- [ ] Criar e editar objetivos, categorias e tarefas; verificar filtros, calendário e histórico.
- [ ] Iniciar, pausar, retomar e concluir foco, testar notificação e cronômetro flutuante com tela bloqueada.
- [ ] Testar funcionamento offline e reconexão com Desktop; criar registros dos dois lados e conferir estados da central.
- [ ] Testar pareamento QR/descoberta e esquecimento preservando dados locais; não testar sobrescrita com dados reais sem backup.
- [ ] Gerar Dump, testar prévia de restore, cancelar e rejeitar ZIP corrompido; restaurar arquivo válido em ambiente de teste.
- [ ] Testar Android 8/9 quando disponíveis (seletor de arquivos) e Android 10+ (Downloads), incluindo permissão de notificação nas versões que exigem.
- [ ] No build oficial de teste, confirmar que a instalação por cima de uma release anterior preserva dados e que a assinatura corresponde à oficial. Não confundir a chave DEV com a de produção.

## Publicação no GitHub (após testes)

1. Confirme todos os arquivos alterados com `git status --short`; revise, faça commit e push para main. O workflow não é executado neste ambiente.
2. Em Actions > FocusFlow Mobile - Release Android > Run workflow, escolha a versão estável X.Y.Z pretendida, maior que todas as releases públicas anteriores quando for atualização. O número 062 é do Auto Updater, não a versão pública. O workflow manual cria apenas artefato, sem publicar.
3. Verifique os secrets de assinatura já existentes e a variável ANDROID_CERT_SHA256. Use a mesma chave oficial. Não publique se a comparação com o pin do app falhar; investigue a origem da chave em vez de trocar o pin ou gerar uma nova chave.
4. Baixe o artefato, teste APK oficial assinado e checksum em dispositivo separado. Somente depois, crie e envie a tag vX.Y.Z do commit aprovado (substitua X.Y.Z pela versão escolhida; não reutilize uma tag).
5. A CI gera um rascunho com FocusFlow-Mobile-X.Y.Z.apk e SHA256SUMS.txt. Revise as notas, teste os assets e publique manualmente como estável/latest. Não publique o ZIP update-062 como asset de instalação.
6. Confirme que a versão oficial anterior oferece a atualização após a publicação e que instalar não exige desinstalação.

Notas sugeridas: dashboard e planejamento aprimorados, interface de configurações e dispositivos reorganizada, tema e idiomas, fluxo de sincronização revisado, backups validados e prévia segura de restauração.

## Evidência desta entrega

- 23/23 programas de regressão Java passaram com -ea, incluindo 26 asserts do verificador de releases, 29 verificações de backup/retry e 816 da visão de sincronização.
- Nesta máquina a biblioteca de símbolos do JDK não está presente: foi usado explicitamente --local-source-target (Java 11 sintaxe/bytecode, não verificação de APIs Java 11). A CI exige --release 11.
- Validação de sintaxe Java, XML, YAML e scripts shell, e integridade do ZIP. Os testes em Android, compilação Gradle/APK, assinatura real e execução da CI permanecem pendentes; nenhum APK foi gerado ou publicado.

## Correção do pacote 062

- Restauradas as constantes QR_REQUEST=606 e LAN_REQUEST=607, presentes no build 058; removidas acidentalmente na reorganização anterior. Corrige os quatro erros de compilação informados no log.
- Todos os caminhos deste ZIP foram validados contra a allowlist real do Auto Updater 4.8.6. O runner permanece em docs/ e o workflow deve ser copiado manualmente pelo comando acima. O pacote substitui o 062 rejeitado; a base registrada deve ser 061. Não é necessário editar os marcadores .installed.
- A validação local de sintaxe não substitui a compilação Android; execute novamente o Auto Reload e confira o resultado.
