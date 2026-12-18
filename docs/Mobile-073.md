# FocusFlow Mobile — BUILD 073
## Redesign mobile-first — etapa 4/7

- Objetivos: lista compacta com nome, categoria, progresso real no período, meta atingida e menu contextual. Arquivados, pesquisa, categoria e gerenciamento de categorias em janela de filtros.
- Criação rápida de objetivo com nome, recorrência e quantidade de pomodoros. Mais opções abre editor completo com rascunho preservado (categoria, descrição e modelos). Nenhuma alteração ao payload ou às revisões sincronizadas.
- Detalhe do objetivo: meta e tempo investido no período, abertura de Foco quando elegível e acesso explícito às tarefas/histórico. Removidos indicadores redundantes e estimativa de duração do resumo.
- Tarefas vinculadas usam os mesmos agrupamentos, checkboxes e menus compactos de Planejar; criação direta já com objetivo e categoria vinculados. Voltar retorna ao resumo e depois à posição anterior da lista.
- Histórico do objetivo: foco acumulado, quantidade de sessões, sessões agrupadas por data, consulta de metas por data e revisões em janelas. Preserva cálculo de metas vigentes e históricas.
- Lista de objetivos limitada inicialmente a 40, sessões a 20, tarefas vinculadas a 40; carregamento incremental por Mostrar mais. Foco e Ajustes não foram reformulados.
