# FocusFlow Mobile — BUILD 076
## Redesign mobile-first — etapa 5/7

- Progresso > Resumo: navegação de período reunida em um único controle com intervalo explícito, anterior/próximo e retorno ao atual quando necessário. Mantém Dia, Semana, Mês, Ano, últimos 7 e últimos 30 dias.
- Cartão principal enfatiza tempo de foco, pomodoros e dias ativos. Exibe também a variação de tempo em relação ao período anterior; comparação completa continua acessível em janela. Quando o período anterior não tem foco, não inventa percentual.
- Gráfico de distribuição em minutos preserva no máximo sete intervalos e passa a mostrar início e fim dos intervalos agrupados. Cada coluna consulta as sessões do intervalo correspondente em uma janela. O resumo abre as sessões do período efetivamente analisado.
- Consistência anual mantém o heatmap estilo Desktop/GitHub, o ano independente do filtro do resumo, temas, dias ativos, sequência atual e consulta do dia por toque.
- Distribuição por objetivo mostra até três grupos com nome, tempo, pomodoros e participação no total. Inclui sessões sem objetivo e objetivos indisponíveis, quando existentes. Detalhe completo em janela paginada (20 grupos por página), com categoria e acesso às sessões.
- Cumprimento de metas apresenta proporção e contagem de períodos avaliados; critérios e comparação anterior acessíveis sem sair do Resumo. Ausência de períodos completos não é tratada como zero por cento.
- Mantém português/inglês, temas, navegação, dados e sincronização existentes. O fluxo de Play direto e a pergunta de conclusão das builds 074/075 não foram alterados.
- Sessões/Histórico: reformulação da linha do tempo permanece para etapa 6 (próximo build).

## Validação
- Testes Java executados com sucesso: MobileAnalytics (19.283 verificações), MobileDashboardSnapshot (18), MobileHistory (13.173), MobileHistoryBrowser (40), MobileFocusPlan (33), MobileTaskCompletion (16) e MobileGoalDetails (17). Sintaxe das três classes Java alteradas verificada.
- Compilação e teste visual Android exigem o projeto completo com Gradle/SDK; executar o Auto Reload e conferir no dispositivo antes de publicar.
