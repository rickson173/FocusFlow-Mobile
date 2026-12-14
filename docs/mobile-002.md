# FocusFlow Mobile — Update 002

Destino: `C:\Dev\Projetos\FocusFlow-Mobile`, Android Studio. Pré-requisito Mobile 001. Não altera o Desktop 082 nem Gradle, manifest ou recursos do Mobile 001. Sem dependências novas.

## Instalação e conferência
1. Pare o app/build; aplique o ZIP pelo Atualizador 2.0 e confirme `[Mobile] Instalado`.
2. Abra o projeto e execute Run no celular (API 26 ou superior; compileSdk 30+ como no 001).
3. Em Planejar, crie uma tarefa e um objetivo semanal (meta de 1 a 200 pomodoros); conclua/reabra a tarefa. Confira as contagens no Início e a quantidade de eventos na Central de dispositivos.
4. Feche e reabra o app, troque de tema, gire a tela; os dados devem permanecer. Não limpe dados nem desinstale o app: ainda não existe exportação/recuperação mobile.
5. Histórico e métricas de foco ficam zerados até o cronômetro funcional. Não há sessões de exemplo, nem rede ou QR neste update.

## Dados
- SQLite nativo privado (`focusflow-mobile.db`, schema 1), com identidade inicial do Mobile 001 preservada no banco. Sem migração destrutiva. Falhas na leitura não são representadas como zeros.
- `sync_events` e `sync_heads` são gravados na mesma transação; UUID por ação, sequência original, timestamp UTC, versão, ancestral, conteúdo anterior/posterior, origem LOCAL. Exclusões podem ser representadas por tombstones na camada de dados, mas a interface ainda não permite excluir. Gravação sem mudança não cria evento. Controle de versão esperado impede editar uma versão antiga.
- Campos e JSON canônico compatíveis com Desktop 082 para TASK/GOAL/SESSION (registros criados com todos os campos). Não é ainda um cliente do protocolo: falta integração de transporte, importação de eventos e conflitos, confirmação de recebimento, pareamento, configuração do cronômetro e lote FOCUS/SESSION. O esquema não é uma cópia do banco Desktop e não deve ser transferido como arquivo.
- Dashboard: foco e pomodoros concluídos hoje, tarefas pendentes e objetivos ativos gerais, últimos 7 dias (minutos por dia), sequência conforme histórico e fuso local. Atualiza ao navegar, retomar o app ou salvar alterações. A lista rápida mostra até três tarefas pendentes por UUID (sem prioridade/prazo nesta fase). Planejar lista todos os registros locais. Cadastro básico: nome, meta semanal; edição de título/prazo/categoria, exclusão, filtros e calendário chegam no próximo update.
- Acesso SQLite síncrono nesta fase inicial, sem rede. Paginação e operações assíncronas recomendadas antes de grandes volumes/importação.

## Validação
- `MobileDataSelfTest` (main Java, sem Android): 23 verificações, inclusive UTC/fuso, datas, sequência, codec, estados e entradas inválidas.
- 1000 payloads comparados com o codec real `EventChanges.json` do Desktop 082.
- SQLite Python: schema, rollback, unicidade de sequência, chave estrangeira, tombstone. Não substitui testes da implementação Android.
- Sintaxe Java e integridade ZIP conferidas. Sem SDK Android no ambiente: não foi compilado APK nem executado o SQLiteOpenHelper/Activity no dispositivo.
