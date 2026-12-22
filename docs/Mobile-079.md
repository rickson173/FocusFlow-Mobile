# FocusFlow Mobile — BUILD 079
## Gestos em Planejar e avisos de atraso no Início

- Deslizar uma tarefa ou objetivo para a esquerda revela a ação Excluir. Um gesto suficientemente longo abre a confirmação de exclusão existente; gesto curto retorna à posição inicial. O scroll vertical, toque na linha, Play, menu e confirmação continuam disponíveis.
- Tarefas vinculadas exibidas nos detalhes de objetivos também suportam o gesto. Objetivos com tarefas vinculadas ainda respeitam a proteção existente: desvincular as tarefas ou arquivar antes de excluir.
- Início > Avisos de atraso: conta avisos ainda não dispensados; a janela permite dispensar individualmente (×), limpar todos os avisos visíveis ou restaurar avisos dispensados.
- Dispensar é preferência local persistida pelo ID da tarefa e prazo, sem alterar o registro, conclusão, atraso, histórico ou sincronização. Se o prazo mudar para outro dia atrasado, surge um novo aviso. Planejar continua exibindo todas as tarefas atrasadas independentemente da preferência.
- Preserva o redesign de Foco (078) e histórico (077).
- Próxima etapa acordada: cronômetro livre crescente, sessão livre separada de pomodoro, contabilização do tempo efetivamente trabalhado e compatibilidade Desktop/Mobile. Não implementado neste pacote: os fontes atuais do Desktop são necessários para revisar o protocolo, histórico e métricas dos dois aplicativos.

## Validação
- Testes Java: MobileSwipeDecision (10), MobileOverdueNotices (10), MobileDashboardSnapshot (18), MobileTaskGroups (16), MobileFocusPlan (42), MobileTaskCompletion (16), MobileFocusLayout (784).
- Sintaxe Java verificada, ZIP incremental validado. Teste de gestos, aparência e compilação Android completos permanecem pendentes no dispositivo.
