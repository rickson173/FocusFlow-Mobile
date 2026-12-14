# FocusFlow Mobile 007
Requer Mobile 006 e Desktop 082. Sem nova dependência Gradle. Migração SQLite 1 → 2 preserva dados; faça backup do dispositivo antes do teste. Não use versões antigas com o banco migrado.

1. No PC, pareie o celular pelo QR Code (se ainda não pareado), feche o QR e habilite a rede local.
2. No Android: Ajustes > Dispositivos e sincronização > Sincronizar agora. Confirme o compartilhamento do diário, inclusive versões anteriores e exclusões. Para repetição automática, habilite a opção correspondente. Ela vem desligada.
3. O aplicativo tenta sincronizar em primeiro plano a cada 15 s após sucesso; falhas aumentam o intervalo até 60 s. Reencontra o PC via descoberta IPv4 e valida certificado e credencial. Uma operação já iniciada pode terminar após sair da tela.
4. No PC 082, aplique alterações recebidas pela central manualmente e reabra o aplicativo conforme a instrução exibida. O celular aplica tarefas e objetivos compatíveis após concluir a leitura da fila. Conflitos, resoluções, histórico, cronômetro e outros tipos ficam preservados no inbox; ainda não são aplicados no celular. A diferença de relógio é estimada e exibida, não corrige automaticamente sessões.
5. O banco mobile fica vinculado ao primeiro PC com sincronização autorizada; esquecer credenciais não libera o envio a outro PC. Migração explícita entre PCs ainda não implementada.

Testes realizados: compilação das classes Java independentes, 20 verificações de comunicação TLS com SyncServer do Desktop 082 e classificação causal, esquema/rollback/duplicidade no SQLite Python, análise sintática dos arquivos Java. Não houve build Android, execução SQLite Android, teste de câmera ou rede física. O servidor de teste utilizou armazenamento em memória, não o JDBC do Desktop. A sincronização automática em segundo plano e resolução dos conflitos no celular serão etapas futuras.
