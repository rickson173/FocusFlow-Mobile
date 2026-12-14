# FocusFlow Mobile 005 — Histórico e estatísticas

Destino: C:\Dev\Projetos\FocusFlow-Mobile. Requer Mobile 004. Não altera Desktop 082, Gradle, banco ou protocolo. O ZIP contém apenas os arquivos novos e modificados.

- Histórico local de sessões concluídas, 20 por página, com detalhes de início, término, duração, tarefa e objetivo registrados.
- Períodos: dia, semana (segunda a domingo), mês, ano, últimos 7 e últimos 30 dias. Navegação entre períodos, busca por nome registrado, seleção por identificador de objetivo (inclusive excluídos) ou sem objetivo.
- Totais de minutos, pomodoros e dias ativos após filtros; sequência de dias geral, sem filtro. Gráfico de até sete faixas contíguas de dias, com escala relativa ao maior total do período.
- Consistência mensal geral, não sujeita à busca: dias futuros desabilitados, níveis por minutos (0, 1–24, 25–49, 50–99, 100+), toque no dia limpa busca e objetivo para mostrar todas as sessões do dia.
- Estatísticas por objetivo no período filtrado; metas atuais separadas dos filtros. O progresso usa a revisão vigente e conta apenas desde o início do período ou da revisão (se posterior); não avalia cumprimento histórico de metas. Sessões arquivadas no diário de eventos não contam, somente registros SESSION ativos.
- Horários convertidos para o fuso local a partir do instante UTC de conclusão. Não há comunicação com PC ainda. Não grava ou modifica histórico, nem inclui sessões de descanso.

Validação: javac --release 8 das classes portáteis e quatro testes independentes (MobileData 23, MobilePlanning 23, MobileFocus 30, MobileHistory 13173 verificações, incluindo calendário, fuso, revisões, filtros e limites de paginação). Parser Java do JDK validou a sintaxe de MainActivity. A compilação Android e a interface real não foram executadas, pois o Android SDK não está disponível no ambiente. Testar no Android Studio após aplicar.

Teste sugerido: concluir sessão de foco, abrir Histórico, conferir detalhes, filtrar o dia, alternar objetivos, testar tema claro e escuro, verificar mês anterior, conferir progresso de uma meta e reabrir o aplicativo.

Correção de compilação (classe R): MainActivity resolve os recursos pelo nome e pelo pacote efetivo do aplicativo após onCreate, evitando a dependência direta da classe R gerada no namespace do Gradle. Inclui todos os recursos do FocusFlow e regras de preservação para resource shrinking. Não altera namespace, applicationId ou Gradle do projeto do usuário. Se o erro persistir, verificar primeiro erro do AAPT/Gradle e o namespace do módulo app.
