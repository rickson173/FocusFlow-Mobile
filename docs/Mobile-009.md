# Mobile 009 — central de conflitos e correção ZXing

Destino: Android Studio, C:\Dev\Projetos\FocusFlow-Mobile. Desktop 082 permanece intacto.

Este ZIP é cumulativo para app/src/main, incluindo o método choice() do 008, os recursos e as classes do 007. Não substitui Gradle, local.properties nem banco de dados. Pode instalar sobre 007 ou 008. Feche o app antes de atualizar.

Após o ZIP, execute docs/Corrigir-ZXing-Mobile.bat (ou o BAT enviado separadamente). Ele adiciona implementation("com.journeyapps:zxing-android-embedded:4.3.0") ao Gradle existente, se ausente, e cria um backup. Se falhar, adicione manualmente ao bloco dependencies. Sincronize o Gradle e recompile o APK. A câmera e o manifesto mesclado dependem da biblioteca.

Ajustes > Dispositivos e sincronização > Central de conflitos. Compare os dados, versões, dispositivo e horário. A resolução simples cria um evento RESOLVE com dois pais, mantendo ambos no diário. Requer ramos diretos do mesmo ancestral e nenhuma outra alteração pendente da entidade; a escolha é revalidada no momento da transação. Eventos de cronômetro, histórico e divergências complexas permanecem protegidos. O Desktop 082 continua exigindo aplicação manual e reabertura. Não houve migração do banco (versão 2).

Validação: 35 verificações Java puras de resolução, exclusão, serialização e descrição; análise sintática dos 13 arquivos Java; XML e ZIP. Sem Android SDK, não foi possível compilar APK ou testar SQLite Android, câmera, integração completa ou execução do BAT no Windows.
