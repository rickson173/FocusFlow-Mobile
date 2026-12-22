# FocusFlow Mobile — BUILD 082
## Resumo reconstruído e filtros de Sessões
- Resumo substituído por recortes móveis de 7, 30 e 365 dias (incluindo hoje), sem os antigos cartões comparativos, gráficos extensos ou índices de cumprimento.
- Tempo investido, dias ativos e média apenas nos dias com registro. Divisão entre pomodoros e sessões livres usando o tempo efetivo em milissegundos.
- Consistência: sequência atual, calendário compacto de 7/30 dias e mapa anual móvel de 365 dias em formato GitHub, com navegação horizontal no período longo. Toque num dia abre as sessões em modal. Não contabiliza dias futuros; sessões de menos de um minuto também marcam consistência.
- Onde foi seu tempo: até quatro objetivos mais representativos, com tempo e participação visual; lista completa por ação. Sem objetivo inclui tarefas avulsas. Toque abre sessões daquele objetivo no período, sem trocar de aba.
- Filtro das Sessões: modal arredondado com busca, períodos em botões, datas personalizadas quando selecionadas, seletores de objetivo/categoria com busca para listas longas, Limpar (rascunho), Fechar e Aplicar. Preserva os filtros existentes, a paginação, a seleção de datas e os objetivos históricos/arquivados.
- Filtro só é alterado ao aplicar; fechar descarta alterações. Nenhuma alteração no modelo de armazenamento, sincronização ou aparência da listagem de Sessões.

## Validação
MobileProgressSummary (138), MobileHistoryBrowser (72), MobileHistory (13173), MobileAnalytics (19283), MobileFreeFocus (14), MobileFocusChoices (15), MobileDashboardSnapshot (18) e MobileGoalDetails (17): passaram. Sintaxe Java verificada. Compilação Android, layout real, teclado e navegação do modal devem ser verificados no aparelho.
