# FocusFlow Mobile — BUILD 084

## Planejamento unificado
- Remove a divisão entre Tarefas e Objetivos. Um único fluxo de Planejar reúne tarefas avulsas por prazo e objetivos com suas tarefas vinculadas.
- Cada grupo pode ser recolhido/expandido; tarefas aparecem inicialmente em pequenos lotes (5 avulsas, 3 por objetivo), com ação Mostrar mais. Objetivos paginados em lotes de 12, priorizando ativos com atrasos.
- Mantém progresso dos objetivos, detalhes, menu, início de foco, edição e exclusão por gesto. Botão Criar permite escolher tarefa ou objetivo; o + de um objetivo cria tarefa já vinculada.
- Filtro único com busca, categoria, estado/prioridade das tarefas, prazo, acesso a categorias e objetivos arquivados. Filtros de tarefa mantêm os respectivos objetivos visíveis. Padrão: tarefas pendentes, sem restringir prazo, com objetivos ativos.
- Tarefas de objetivos arquivados continuam visíveis quando correspondem ao filtro, evitando desaparecer registros. Vínculos indisponíveis aparecem em grupo próprio, sem modificar o vínculo original. A opção Mostrar todos os arquivados inclui ainda objetivos arquivados sem tarefas correspondentes quando não há filtro específico de prazo, prioridade ou estado concluído/atrasado.
- Sem mudança de esquema, registros, regras de exclusão, sincronização ou Desktop.

## Validação
MobileUnifiedPlanning (21), MobileTaskGroups (16), MobilePlanning (29), MobileGoalDetails (17), MobileDashboardSnapshot (18), MobileFocusChoices (15), MobileUnifiedProgress (13), MobilePlanningCalendar (15482) e MobileGoalDraft (99) passaram. Sintaxe Java verificada. Compilação Android, gestos e aparência real ainda devem ser conferidos no dispositivo.
