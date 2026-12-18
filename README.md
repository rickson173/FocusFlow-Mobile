# FocusFlow Mobile

![License](https://img.shields.io/badge/License-MIT-green)
![Platform](https://img.shields.io/badge/Platform-Android-green)
![Language](https://img.shields.io/badge/Language-Java-orange)
![Status](https://img.shields.io/badge/Status-In%20Development-purple)

**Sua produtividade, em qualquer lugar.**

FocusFlow Mobile é um aplicativo gratuito e open source de produtividade para Android, desenvolvido para organizar tarefas, acompanhar objetivos e melhorar a concentração.

## Funcionalidades

- Cronômetro Pomodoro personalizável.
- Gerenciamento de tarefas e objetivos.
- Dashboard de produtividade.
- Calendário e planejamento.
- Histórico de sessões de foco.
- Temas personalizados e animações.
- Mascote virtual interativo.
- Notificações de foco.
- Backup local e restauração de Dump.
- Funcionamento completamente offline.
- Descoberta automática de dispositivos.
- Pareamento por solicitação ou QR Code.
- Sincronização criptografada pela rede local.
- Mesclagem e substituição de dados entre dispositivos.

## Integração com o Desktop

O FocusFlow Mobile funciona de maneira independente, sem necessidade de um computador conectado.

A sincronização com a versão Desktop é opcional.

**[Conheça o FocusFlow Desktop](https://github.com/rickson173/FocusFlow)**

## Privacidade

Seus dados de produtividade permanecem nos seus dispositivos. Não é necessário criar uma conta ou contratar uma assinatura. A sincronização opcional usa a rede local; o aplicativo consulta o GitHub para verificar atualizações oficiais. Os backups ZIP locais não são criptografados e devem ser guardados em local privado.

## Tecnologias

- Java
- Android SDK
- Gradle
- SQLite
- TLS
- ZXing

## Compilação

Clone este repositório e abra o projeto no Android Studio. Aguarde a sincronização do Gradle e execute o aplicativo em um emulador ou dispositivo Android.

Para gerar um APK de desenvolvimento no Windows:

```powershell
.\gradlew.bat assembleDebug
```

## Testes e preparação de release

Android 8.0 ou superior (API 26). O projeto atual usa SDK 36. A compilação DEV é separada da instalação pública, com identificador e assinatura próprios.

Execute os testes Java independentes na raiz do repositório usando um JDK completo:

```powershell
java docs/FocusFlowSelfTests.java
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

O primeiro comando executa as regressões com asserções ativas, sem SDK Android; o segundo valida a integração com o Gradle. A publicação requer verificação adicional em um dispositivo Android e teste de sincronização com o Desktop.

Consulte o [checklist de release](docs/Mobile-062.md) antes de criar uma tag pública, considerando a [remoção do temporizador flutuante no build 063](docs/Mobile-063.md).

## Downloads

Os APKs oficiais serão disponibilizados na seção [Releases](https://github.com/rickson173/FocusFlow-Mobile/releases).

## Desenvolvimento

Projeto em desenvolvimento ativo. Algumas funcionalidades ainda podem apresentar instabilidades.

Sugestões, relatos de bugs e contribuições são bem-vindos.

## Licença

Distribuído sob a licença [MIT](LICENSE).

---

Desenvolvido por **kaue-dev**.