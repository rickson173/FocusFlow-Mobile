# FocusFlow Mobile — BUILD 075
## Correção de Play direto (antes da etapa 5)

- Play de uma tarefa pendente e elegível, tanto na lista geral quanto nas tarefas vinculadas, seleciona a tarefa por ID, associa o objetivo atual, navega para Foco e inicia imediatamente um intervalo de foco pela rotina existente. O menu passa a indicar "Iniciar foco".
- A duração respeita o próximo intervalo configurado, incluindo personalizações existentes. A rotina de início revalida as entidades e a versão do cronômetro, sem criar sessão se já houver intervalo em andamento.
- Se houver pergunta de conclusão anterior pendente, Foco abre com a pergunta e o novo intervalo só poderá começar depois da resposta. Não ignora a regra da build 074.
- Nenhuma mudança ao formato de dados ou sincronização. Não inicia sessões de tarefas concluídas, excluídas, ou vinculadas a objetivos arquivados/indisponíveis.
