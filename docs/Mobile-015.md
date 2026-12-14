# Mobile 015 — Temporizador externo ampliado

Requer Mobile 014; Desktop 086 permanece inalterado.

- Notificação personalizada compacta (25sp) e expandida (46sp), com Chronometer do Android e cores dos temas. Expandir pela seta do sistema. O layout pode variar com o fabricante e escala de fonte.
- Janela flutuante de até 216dp de largura, dígitos de até 42sp, estado separado e progresso. Arrastar para mover; tocar para abrir o app.
- A notificação usa a mesma referência temporal do cronômetro, sem repostar a cada segundo. Mantidos o canal e as permissões existentes.
- Nenhuma alteração nos dados, Gradle, pareamento ou protocolo.

Validação: análise sintática Java, XML e referências de recursos, comparação dos arquivos de sincronização e integridade ZIP. APK e aparência real no Android não testados neste ambiente.
