# FocusFlow Mobile — BUILD 086

## Planejar e Progresso compactos
- Seções recolhidas por padrão, com cabeçalhos menores, contagens, área de toque acessível e setas para abrir/recolher. O conteúdo é criado apenas quando aberto.
- Estado de expansão independente por grupo e aba, preservado na navegação e no estado salvo da Activity. Expansão local com animação de tamanho quando as preferências permitem.
- Planejar mantém Criar, Filtrar e Calendário. Resumo compacto informa atrasadas, pendentes para hoje e objetivos correspondentes aos filtros. Tarefas avulsas, objetivos e vínculos indisponíveis possuem seções próprias; objetivos apresentam quantidade de tarefas, atrasos e pomodoros da meta. Detalhes, criação vinculada, exclusão por gesto e edição continuam acessíveis.
- Seis objetivos por lote; expansão de cada grupo mantém as tarefas ordenadas por prazo. Paginação e filtros anteriores preservados.
- Progresso mantém período e filtro, tempo investido, pomodoros, sessões livres e dias ativos em área menor. Consistência, Sessões, Tempo por objetivo e Estatísticas detalhadas agora são expansíveis.
- Sessões paginadas (10 por página como padrão inicial; opções anteriores mantidas). Distribuição de tempo mostra até cinco grupos inicialmente, com acesso a todos. Calendário e totais mantêm a mesma base de registros filtrados.
- Nenhuma mudança de armazenamento, foco, sincronização ou Desktop. Início do build 085 preservado.

## Validação
MobileCompactSections (11), MobileUnifiedPlanning (21), MobileUnifiedProgress (13), MobileTaskGroups (16), MobileHistoryBrowser (72), MobileGoalDetails (17), MobileLearning (152) e MobileFreeFocus (14): passaram. Sintaxe Java verificada. Compilação Android, dimensões visuais, animação e gestos ainda precisam de validação no aparelho.
