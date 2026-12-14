# Mobile 004 — Cronômetro local

Pré-requisito Mobile 003. Desktop 082 não muda. Instale pelo Atualizador 2.0 e execute pelo Android Studio. Não há nova dependência nem migração de schema (SQLite v1).

## Funcionamento
- Foco 1–180 min (padrão 25), descanso 1–60 min (padrão 5), configuráveis na tela Focus.
- Seleção opcional de tarefa e objetivo; objetivo vinculado à tarefa tem precedência. A sessão conserva os nomes registrados no início.
- Anel de progresso com cores do tema; início, pausa, retomada e cancelamento confirmado. Após conclusão, sugere a fase oposta; início da próxima fase manual.
- Estado persistente no head FOCUS/active. Âncora UTC e tempo restante; atualização visual só enquanto Activity está em primeiro plano. Ao voltar, recalcula a sessão, mesmo após encerramento do processo. A conclusão durante ausência é registrada ao reabrir, com o prazo original no histórico. Sem serviço foreground, notificação ou alarme exato nesta versão. Alteração manual do relógio pode afetar a contagem; ajuste remoto ainda não está integrado.
- Eventos START/PAUSE/RESUME/FINISH/CANCEL. Conclusão de foco insere SESSION com ID do intervalo e FINISH na mesma transação, com mesmo batch_id, occurred_at e sequências adjacentes. Descanso e cancelamento não entram no histórico.
- Durações padrão ficam locais em SharedPreferences; sincronização de preferências ainda não habilitada.

## Testes
- MobileFocusSelfTest (30), MobilePlanningSelfTest (23), MobileDataSelfTest (23) em Java 8.
- Comparação com FocusSnapshot do Desktop 082: 2.880 cálculos de tempo e validações das transições em todas as durações.
- Schema SQLite e simulação de commit/rollback do lote; não substitui teste real do SQLiteOpenHelper.
- Parse sintático das oito classes Java. Sem Android SDK neste ambiente, APK e execução Android pendentes.

## Teste no aparelho
1. Configure foco de 1 minuto, selecione uma tarefa e inicie. Pause, aguarde, retome e deixe terminar. Confira um único pomodoro no histórico e Dashboard.
2. Inicie outro foco, saia do aplicativo, aguarde o prazo e reabra. Confira conclusão única após reabertura.
3. Inicie descanso e deixe terminar; não deve gerar pomodoro.
4. Cancele foco antes do prazo; não deve gerar pomodoro. Confira a persistência de sessão pausada após fechar e reabrir.
5. Alterne os temas e confira legibilidade do anel.
