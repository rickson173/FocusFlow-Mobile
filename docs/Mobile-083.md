# FocusFlow Mobile — BUILD 083

## Progresso unificado
- Remove a navegação interna Resumo/Sessões: uma tela de Progresso reúne visão geral, consistência e histórico de sessões.
- Um filtro compartilhado (período, objetivo, categoria e busca) alimenta indicadores, calendário e lista. Padrão: últimos 7 dias; filtros já salvos continuam válidos.
- Tempo investido, pomodoros, sessões livres e dias ativos calculados sobre todos os registros filtrados, não somente a página atual.
- Calendário compacto e mapa horizontal para períodos longos; exibe até os últimos 365 dias do intervalo selecionado, sem limitar os totais nem a lista.
- Estatísticas detalhadas em modal: médias, divisão de tempo e objetivos. Toque em dia ou objetivo abre as sessões correspondentes, mantendo os filtros aplicáveis.
- Mantém o histórico paginado e os dados existentes. Sem alteração de armazenamento, sincronização ou Desktop.

## Validação
MobileUnifiedProgress (13), MobileProgressSummary (138), MobileHistoryBrowser (72), MobileHistory (13173), MobileAnalytics (19283), MobileFreeFocus (14), MobileFocusChoices (15) e MobileDashboardSnapshot (18): passaram. Sintaxe Java verificada. Compilação Android e aparência no dispositivo ainda não verificadas.
