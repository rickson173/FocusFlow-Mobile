# FocusFlow Mobile — BUILD 070
## Redesign mobile-first — etapa 1/7

- Base de design compartilhada: MobileDesign (tokens de espaçamento, tamanho, hierarquia e papéis de cor) e MobileUi (componentes nativos reutilizáveis).
- Navegação de cinco destinos: Início, Planejar, Foco, Progresso, Ajustes. Ícone selecionado dentro de cápsula; rótulo separado e adaptável à largura. Alvos com pelo menos 48 dp.
- Progresso agrupa Resumo (estatísticas) e Sessões (histórico) com controle segmentado único; o Início passa a ter apenas visão geral. Estado anterior das estatísticas é redirecionado corretamente ao restaurar a Activity. Identificadores internos permanecem estáveis.
- Componentes de superfície sem contorno permanente, espaçamento consistente e botões mais simples usados em Início, Planejar e Progresso; a aba Planejar usa o novo controle Tarefas/Objetivos.
- Foco, Ajustes e Sincronização preservam seus componentes internos. A navegação comum foi atualizada.
- Nenhuma mudança em dados, rede, temporizador, backup ou sincronização. As telas internas de Início, Tarefas, Objetivos, Estatísticas e Histórico serão reconstruídas nas próximas etapas.

### Etapas futuras
2. Início centrado no dia.
3. Tarefas compactas e filtros sob demanda.
4. Objetivos e seus detalhes.
5. Progresso e estatísticas.
6. Histórico como linha do tempo.
7. Refinamento e testes de usabilidade, resolução e dados volumosos.
