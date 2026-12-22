# FocusFlow Mobile — BUILD 078
## Refinamento da tela Foco (solicitação do usuário)

- Remove os cartões Preparar sessão, Meta do objetivo e Duração desta sessão da tela principal de Foco.
- Engrenagem no canto superior direito abre os ajustes de duração da fase atual, incluindo opções rápidas, duração personalizada, restaurar padrão e configurar durações padrão. Durante um intervalo ativo a duração é apenas consultável.
- Relógio circular centralizado horizontal e verticalmente no espaço útil quando os controles cabem. Em telas menores, modo paisagem, fontes grandes ou pergunta de conclusão, prioriza os controles e permite rolagem para não sobrepor elementos.
- Remove a legenda de tempo restante debaixo dos números e a linha de tempo decorrido/percentual. Preserva o estado dentro do relógio e o progresso visual do anel.
- Botões Iniciar/Pausar/Continuar, Reiniciar e Cancelar ficam abaixo do relógio. O seletor único abaixo dos botões permite escolher qualquer tarefa pendente elegível (mesmo com outro objetivo), um objetivo ativo ou foco sem vínculo.
- Ao escolher uma tarefa, seu objetivo é vinculado automaticamente pelo ID atual; ao escolher apenas objetivo, o vínculo de tarefa é removido. Os nomes da tarefa/objetivo selecionados aparecem no seletor. Durante foco em andamento ficam somente para leitura, protegendo o vínculo registrado. Descanso não tem vínculo e preserva a seleção preparada.
- Pergunta pós-pomodoro sobre tarefa concluída ou necessidade de mais pomodoros permanece disponível, abaixo do relógio quando aplicável. Mantém início direto pelo Play, regras de sincronização, notificações, dados, duração e histórico. Mascote opcional preservado.
- Não altera versão pública, configuração de assinatura, protocolo nem banco de dados.

## Validação
- Testes Java aprovados: MobileFocusLayout (784), MobileFocusPlan (42), MobileFocus (30), MobileTaskCompletion (16), MobileTimerUi (20), MobileAnalytics (19.283), MobileHistoryBrowser (72), MobileDashboardSnapshot (18).
- Sintaxe Java e XML do ícone verificada. Compilação Android completa e conferência visual no celular permanecem pendentes; validar com Auto Reload. A revisão ampla da usabilidade das outras telas ainda não foi realizada neste build.
