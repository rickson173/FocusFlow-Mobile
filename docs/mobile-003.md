# FocusFlow Mobile 003 — Planejamento

Aplicar após Mobile 002. Desktop 082 não é alterado. Não muda o Gradle, Manifest, schema SQLite ou versão do banco. Todos os comandos de edição, conclusão, reabertura, arquivamento e exclusão usam MobileDatabase.write com a versão esperada do registro; a atualização da entidade e o evento são transacionais.

- Planejamento dividido entre Tarefas e Objetivos.
- Calendário mensal recolhível, navegação mensal, contagem de tarefas por prazo (inclui concluídas), seleção de dia, Hoje e Todos os dias. A seleção de dia combina com os filtros.
- Tarefas: criação, edição, conclusão, reabertura e exclusão confirmada. Título, descrição, categoria, objetivo, prioridade e prazo. Busca sem distinção de acentos, filtros por situação, categoria e prioridade. Ordenação: pendentes, prazo, prioridade, título.
- Objetivos: criação, edição, arquivamento, reativação, exclusão confirmada. Metas diárias, semanais ou mensais de 1 a 200 pomodoros. Alteração de meta/período preserva revisões anteriores (mesmo formato do Desktop). Categorias padrão iguais às do Desktop. Objetivo com tarefa vinculada não pode ser excluído, mas pode ser arquivado.
- Não há transporte de rede nem cronômetro funcional nesta etapa. Não há biblioteca de modelos, gráfico de evolução de objetivos ou edição de categorias personalizadas. Filtros de planejamento são mantidos durante a vida da Activity, não após sua recriação.

Validação: MobileDataSelfTest (23 checks) e MobilePlanningSelfTest (23 checks) compilados e executados com Java; sintaxe dos arquivos Java verificada. Android SDK indisponível neste ambiente: APK, comportamento visual e SQLite Android real ainda precisam ser testados no dispositivo. Não foram feitas mudanças no banco.

Teste manual: criar tarefa com prazo, prioridade e objetivo; selecionar data no calendário; filtrar por categoria e situação; editar, concluir, reabrir e excluir; criar objetivos nos três períodos, editar meta, arquivar e reativar; tentar excluir objetivo vinculado; reiniciar o app e conferir dados e contagem de eventos na central.
