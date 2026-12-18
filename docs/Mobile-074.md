# FocusFlow Mobile — BUILD 074
## Correção da regra de conclusão (antes da etapa 5)

- Retira checkboxes de conclusão/reabertura da lista de tarefas e das tarefas vinculadas a objetivos.
- Tarefas elegíveis mostram ação Abrir foco. Tarefas concluídas têm apenas indicação de estado; nunca permitem alterar conclusão diretamente da lista.
- Após um pomodoro efetivamente concluído e vinculado a uma tarefa ainda pendente, a aba Foco pergunta se a tarefa terminou. Concluir tarefa grava o estado, Mais pomodoros mantém pendente. O registro de sessão e o progresso da meta já são contabilizados independentemente da resposta.
- A oferta exige evento FINISH válido, sessão persistida correspondente e tarefa existente pendente. Descanso, cancelamento, pausa, sessão sem tarefa ou sessão sem registro não oferecem conclusão. A verificação é refeita atomicamente no banco ao confirmar, sem sobrescrever outras informações.
- O usuário pode responder após voltar ao Foco (inclusive depois de descanso). Resposta negativa é guardada localmente por intervalo e uma nova sessão pode fazer nova pergunta. O início do próximo Foco aguarda a resposta, mas o descanso permanece disponível.
- Ajusta somente Android; o PC ainda permite marcação manual e deverá ser alinhado separadamente se a regra for aplicada também à origem desktop. Estados de tarefas já existentes/sincronizadas são respeitados; não há migração destrutiva ou alteração do formato dos eventos.
