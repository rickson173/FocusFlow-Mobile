# FocusFlow Mobile — BUILD 063

Requer 062 corrigido. Primeiro ajuste após a etapa 18/18.

- Retira o temporizador flutuante sobre outros aplicativos: implementação da janela e gestos removida de FocusForeground, permissão SYSTEM_ALERT_WINDOW removida do manifesto, opções removidas das configurações e da pesquisa PT/EN. Preferências antigas de janela são descartadas no próximo carregamento. A tela Foco não tem mais o card Temporizador externo.
- O Pomodoro, notificações do Android com contagem regressiva e comandos pausar/continuar, alertas de conclusão e sincronização durante sessão ativa são mantidos. Nenhuma alteração de protocolo, banco ou identidade do aplicativo.
- Novo ícone adaptativo Android API 26+: fundo roxo 100% preenchido, relógio branco centralizado na área segura. Android 13+ tem versão monocromática própria para ícones temáticos; o launcher continua controlando seu formato e efeitos. Mantém identidade visual sem o quadrado arredondado menor/transparente anterior.
- README e pesquisa de configurações refletem a remoção. Testes de UI pura agora verificam os comportamentos restantes do temporizador e que pesquisas por janela flutuante não retornam opção.

Validação: fontes Java analisadas sintaticamente; recursos XML e ligações do manifesto verificados; 23 suítes Java com asserções ativas; caminhos do ZIP conferidos com as regras reais do Auto Updater 4.8.6. Compilação Android e inspeção no launcher, notificações e execução em segundo plano devem ser confirmadas no dispositivo. Se o launcher mantiver o ícone antigo em cache, remova apenas o atalho da tela inicial e adicione-o novamente, sem desinstalar o aplicativo.
