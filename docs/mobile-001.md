# FocusFlow Mobile — Update 001

Destino: C:\Dev\Projetos\FocusFlow-Mobile (Android Studio). Desktop 082 não é alterado.

Pré-requisitos: projeto Empty Views Activity, Java, namespace e applicationId `io.github.dcckaue.focusflow.mobile`, minSdk 26 (ou superior), compileSdk 30 ou superior (o projeto recém-criado deve usar o SDK atual). Preserve Gradle, wrapper e local.properties. O ZIP substitui MainActivity e o manifest do projeto inicial, adicionando recursos próprios com prefixo ff_. Não aplique a um projeto com outro package sem ajustar o namespace. Não há novas dependências.

1. Pare builds e feche o app. Coloque o ZIP na pasta monitorada pelo Atualizador 2.0. Verifique o registro [Mobile] Instalado.
2. Abra FocusFlow-Mobile no Android Studio. Confirme o namespace em app/build.gradle.kts e execute Run em um celular ou emulador.
3. Confira Início, Planejar, Focus, Histórico e Ajustes. Altere os quatro temas e modo claro/escuro, reinicie o app e confira a persistência. A central de dispositivos mostra o UUID local, não um pareamento real.

## Escopo
- Interface inicial nativa Java/XML, navegação, oito paletas (quatro temas x claro/escuro), UUID local persistente em SharedPreferences e central de dispositivos sem conexão. O ID pode mudar após limpar dados ou reinstalar. Backups Android da aplicação estão desabilitados para evitar clonagem de identidade.
- Dashboard sem dados fictícios. Tarefas, objetivos, calendário, cronômetro, histórico e rede ainda não operacionais. Nenhuma permissão de rede/câmera solicitada. Sem sincronização real.
- O próximo módulo deverá persistir dados e eventos. O QR do Desktop 082 usa `PairingTicket.toUri()` (focusflow://pair?v=1&device=...&host=...&port=...&pin=...&code=...&expires=...), não o formato PairingCode antigo. Essa estrutura foi conferida no Desktop 082 e deve orientar o futuro leitor. O segredo do convite não deve ser logado.

## Testes
- Sem Android SDK/Gradle neste ambiente: o APK e a compilação Android não foram executados. A validação local é limitada a sintaxe Java, classes puras e integridade/estrutura dos recursos e ZIP.
