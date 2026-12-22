# FocusFlow Mobile — BUILD 081
## Refinamento dos diálogos da tela Foco
- Seleção de tarefa/objetivo em modal temático, sem lista nativa de radio buttons. Opção sem vínculo, tarefas e objetivos agrupados, ícones, indicação do vínculo atual, título e contexto da tarefa. Busca quando há mais de seis itens; aceita consultas com ou sem acentos.
- Linha de vínculo da tela principal também refinada. Uma seleção indisponível continua exigindo nova escolha antes de iniciar.
- Duração do temporizador: apenas botões de minutos, destaque da duração selecionada, indicação discreta do padrão, Fechar e Personalizar. A duração padrão e a personalizada atual permanecem disponíveis mesmo fora dos presets originais. Selecionar o padrão limpa a substituição temporária.
- Personalizar: número grande editável, botões −/+, ajuste em passos de cinco minutos, limites 1–180 para foco e 1–60 para descanso, Fechar e Aplicar. Não altera os padrões compartilhados.
- Configurações > Foco: resumo dos dois tempos, botão Personalizar e editor numérico consistente para os padrões locais; com sincronização ativa, mantém os padrões definidos no Desktop.
- Não modifica armazenamento, sincronização, sessões livres, pomodoros ou conclusão de tarefas. Sessões em andamento não permitem alteração de duração.

## Validação
MobileFocusChoices (15), MobileFocusPlan (42), MobileFocusLayout (784), MobileFreeFocus (14), MobileData (23), MobileTaskCompletion (16), MobileDesign (67), MobilePlanning (29): passaram. Sintaxe Java validada. Build Android, aparência em tela real e comportamento do teclado precisam ser conferidos no celular.
