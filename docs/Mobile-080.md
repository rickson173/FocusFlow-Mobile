# FocusFlow Mobile — BUILD 080
## Sessões livres
- Foco: novo seletor Livre entre Foco e Descanso. Cronômetro crescente HH:MM:SS, sem duração predefinida, engrenagem oculta nesse modo.
- Vinculação opcional a tarefa/objetivo; Play respeita a seleção Livre atual. Pausa, retomada, finalização e descarte com confirmação. Ao finalizar sessão vinculada a tarefa, oferece conclusão explícita.
- Estado local persistido em SQLite; sobrevive a reabertura, com notificação de acompanhamento (toque para abrir). Usa relógio UTC local para medir intervalos; pausas não contam. Se chegar outro intervalo sincronizado, a sessão livre é pausada.
- Finalização cria um evento SESSION único LOCAL/CREATE sem batch e remove o estado local na mesma transação. O campo opcional freeMillis contém o tempo ativo exato; minutes mantém o total de minutos inteiros. Sessões antigas permanecem inalteradas.
- Início, histórico, estatísticas e metas distinguem sessões livres de pomodoros; registro livre não incrementa metas de pomodoro. Tempo livre entra no tempo investido e tem total HH:MM:SS próprio.
- Instalar Desktop 172 antes de finalizar uma sessão livre. Não retroceder para versões antigas após registrar sessões livres.
- Sessão livre em andamento permanece local (não é transferida ao PC nem incluída no dump de sessões concluídas). O registro finalizado sincroniza e participa do backup de registros. Notificação permite abrir o app; controle da sessão livre é feito na tela Foco.

## Testes
MobileFreeFocus (14), MobileData (23), MobileHistory (13173), MobileAnalytics (19283), MobileHistoryBrowser (72), MobileDashboardSnapshot (18), MobileGoalDetails (17), MobileFocusPlan (42), MobileFocus (30), MobileTaskCompletion (16), MobileOverdueNotices (10), MobileTaskGroups (16), MobileFocusLayout (784): passaram no Java. Sintaxe de classes Android verificada. AssembleDebug, SQLite Android, notificação, interação visual e sincronização real devem ser validados no dispositivo.
