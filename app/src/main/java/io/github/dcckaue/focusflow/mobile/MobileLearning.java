package io.github.dcckaue.focusflow.mobile;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Offline, bilingual learning content; no personal records or sync dependencies. */
final class MobileLearning {
    enum Action { TASK, GOAL, PLAN, FOCUS, PROGRESS, REVIEW }
    static final class Copy {
        final String pt,en;
        Copy(String pt,String en){this.pt=pt;this.en=en;}
        String get(boolean english){return english?en:pt;}
    }
    static Copy c(String pt,String en){return new Copy(pt,en);}
    static final class Guide {
        final String id,icon;
        final Copy title,subtitle,intro,example,tipTitle,tipBody;
        final List<Copy> steps;
        final Action action;
        Guide(String id,String icon,Copy title,Copy subtitle,Copy intro,Copy example,Copy tipTitle,Copy tipBody,Action action,Copy... steps){
            this.id=id;this.icon=icon;this.title=title;this.subtitle=subtitle;this.intro=intro;this.example=example;this.tipTitle=tipTitle;this.tipBody=tipBody;this.action=action;
            this.steps=Collections.unmodifiableList(Arrays.asList(steps));
        }
    }
    static final List<Guide> GUIDES=Collections.unmodifiableList(Arrays.asList(
        new Guide("day","ff_calendar",c("Planeje seu dia","Plan your day"),c("Escolha o que merece sua atenção.","Choose what deserves your attention."),
            c("Um plano pequeno e realista é mais útil do que uma lista enorme de intenções.","A small, realistic plan is more useful than a huge list of intentions."),
            c("Em vez de “estudar”, escreva “resolver cinco questões de Java”.","Instead of “study”, write “solve five Java exercises”."),
            c("Organize antes de executar.","Plan before acting."),c("Escolha uma prioridade para hoje e descreva a próxima ação concreta.","Choose one priority for today and describe the next concrete action."),Action.TASK,
            c("Escreva as pendências sem tentar resolvê-las agora.","Write down pending items without trying to solve them now."),
            c("Escolha uma a três prioridades realistas. Deixe espaço para imprevistos.","Choose one to three realistic priorities. Leave room for surprises."),
            c("Em Planejar, crie tarefas com títulos que indiquem uma ação. Coloque prazo apenas se houver necessidade.","In Plan, create tasks with action-oriented titles. Set due dates only when needed."),
            c("Inicie o foco pela tarefa escolhida e retome o planejamento ao terminar.","Start focus from the chosen task and return to planning when finished.")),
        new Guide("goals","ff_goal",c("Defina bons objetivos","Set useful goals"),c("Transforme metas em ações menores.","Turn goals into smaller actions."),
            c("O objetivo indica a direção. As tarefas vinculadas descrevem o caminho; a meta de pomodoros mede sua dedicação.","A goal gives direction. Linked tasks describe the path; the pomodoro target measures your effort."),
            c("Objetivo: aprender Java. Tarefas: revisar classes, escrever um exercício e testar o código. Escolha uma meta semanal compatível com seu tempo.","Goal: learn Java. Tasks: review classes, write an exercise and test the code. Choose a weekly target that fits your time."),
            c("Divida a meta em pequenas ações.","Break your goal into small actions."),c("Um objetivo fica mais fácil de começar quando a primeira tarefa está clara.","A goal is easier to start when the first task is clear."),Action.GOAL,
            c("Descreva o resultado que deseja alcançar.","Describe the outcome you want to achieve."),
            c("Defina uma meta diária, semanal ou mensal de pomodoros que caiba na sua rotina.","Set a daily, weekly or monthly pomodoro target that fits your routine."),
            c("No cartão do objetivo, use + para criar cada tarefa vinculada.","On the goal card, use + to create each linked task."),
            c("Revise a meta periodicamente. Ajuste o esforço sem confundir quantidade de sessões com qualidade do resultado.","Review the target periodically. Adjust effort without confusing session count with quality of results.")),
        new Guide("concentration","ff_focus",c("Melhore sua concentração","Improve your concentration"),c("Escolha uma forma de focar.","Choose a way to focus."),
            c("O FocusFlow oferece contagem regressiva e sessão livre. Use a que combina com a atividade, não com uma cobrança de produtividade.","FocusFlow offers a countdown and free session. Choose the one that fits the activity, not productivity pressure."),
            c("Para revisar um conteúdo, experimente um bloco de foco. Para investigar um problema sem duração previsível, use a sessão livre.","For reviewing material, try a focus block. For debugging an unpredictable issue, use a free session."),
            c("Uma tarefa de cada vez.","One task at a time."),c("Silencie distrações quando possível e use um contador adequado ao que você vai fazer.","Reduce distractions when possible and use a timer suited to the work."),Action.FOCUS,
            c("Escolha a tarefa ou objetivo na tela Foco. Se já existe uma sessão, volte a ela.","Choose a task or goal in Focus. If a session already exists, return to it."),
            c("Use Pomodoro quando quiser um intervalo delimitado. Ajuste a duração pela engrenagem.","Use a pomodoro when you want a defined interval. Adjust duration using the gear."),
            c("Use Livre quando não souber quanto tempo vai gastar. Encerre para registrar o tempo sem contar pomodoro.","Use Free when you do not know how long the activity will take. Finish to record time without counting a pomodoro."),
            c("Faça pausas e decida o próximo passo antes de iniciar uma nova sessão.","Take breaks and decide the next step before starting a new session.")),
        new Guide("pomodoro","ff_focus",c("Método Pomodoro","Pomodoro method"),c("Foco com começo, fim e pausa.","Focus with a start, finish and break."),
            c("Trabalhe em intervalos de concentração separados por pausas. A duração deve combinar com sua atividade e sua rotina.","Work in focused intervals separated by breaks. Choose a duration that suits your activity and routine."),
            c("Se um bloco longo não estiver funcionando, experimente um intervalo menor e reajuste depois.","If a long block is not working, try a shorter interval and adjust later."),
            c("Faça uma pausa de verdade.","Take a real break."),c("Ao terminar um intervalo, pare um pouco antes de decidir se continuará na mesma tarefa.","When an interval ends, pause briefly before deciding whether to continue the same task."),Action.FOCUS,
            c("Escolha uma tarefa específica e configure o tempo na engrenagem do Foco.","Choose a specific task and configure the time using the Focus gear."),
            c("Inicie o temporizador e anote distrações para lidar com elas depois.","Start the timer and note distractions to deal with later."),
            c("Ao terminar, faça uma pausa. Indique se a tarefa foi concluída ou ainda precisa de sessões.","When finished, take a break. Indicate whether the task is finished or needs more sessions.")),
        new Guide("matrix","ff_tasks",c("Matriz de Eisenhower","Eisenhower matrix"),c("Separe urgência de importância.","Separate urgency from importance."),
            c("Considere o prazo e a consequência real de cada tarefa. Urgente não significa automaticamente importante.","Consider the deadline and real consequence of each task. Urgent does not automatically mean important."),
            c("Entrega com prazo hoje: fazer. Aprender algo útil: reservar tempo. Mensagem que pode esperar: adiar ou delegar, se fizer sentido.","Delivery due today: do it. Learning something useful: make time. A message that can wait: defer or delegate if appropriate."),
            c("Nem tudo que é urgente é prioridade.","Not every urgent item is a priority."),c("Reserve tempo para atividades importantes que não têm um prazo imediato.","Make time for important activities without an immediate deadline."),Action.PLAN,
            c("Identifique o que é importante e urgente; faça primeiro.","Identify what is important and urgent; do it first."),
            c("Planeje o importante que não é urgente. Defina uma data se for útil.","Plan important work that is not urgent. Set a date if useful."),
            c("Questione tarefas urgentes de baixo impacto: simplifique, delegue ou renegocie se possível.","Question low-impact urgent tasks: simplify, delegate or renegotiate if possible."),
            c("Em Planejar, revise prioridades e prazos. Retire apenas o que realmente não precisa ser feito.","In Plan, review priorities and due dates. Remove only what truly does not need to be done.")),
        new Guide("blocks","ff_calendar",c("Time blocking","Time blocking"),c("Reserve espaço na agenda.","Reserve space in your schedule."),
            c("Separe partes do dia para tipos de atividade. Não é necessário preencher todos os minutos nem estimar cada tarefa com precisão.","Set aside parts of the day for different activities. You do not have to fill every minute or estimate every task precisely."),
            c("Reserve um bloco para estudo e outro para tarefas administrativas, deixando espaço entre compromissos.","Reserve one block for study and another for administrative work, leaving room between commitments."),
            c("Deixe espaço para imprevistos.","Leave room for surprises."),c("Ao planejar o dia, não ocupe cada minuto. Uma margem ajuda a adaptar sua rotina.","When planning your day, do not fill every minute. Some buffer helps you adapt."),Action.PLAN,
            c("Escolha uma ou duas atividades importantes para reservar em sua agenda pessoal.","Choose one or two important activities to reserve in your personal calendar."),
            c("Crie as tarefas correspondentes em Planejar. O calendário do FocusFlow mostra prazos, não horários reservados.","Create the matching tasks in Plan. FocusFlow's calendar shows due dates, not reserved time slots."),
            c("Quando chegar o bloco, inicie Foco e registre o tempo real da atividade.","When the block arrives, start Focus and record the actual time spent.")),
        new Guide("start","ff_tasks",c("Comece sem procrastinar","Start without procrastinating"),c("Reduza a dificuldade da primeira ação.","Make the first action easier."),
            c("Quando uma tarefa parece grande demais, experimente diminuir o primeiro passo em vez de exigir motivação para terminar tudo.","When a task feels too large, try shrinking the first step instead of demanding motivation to finish everything."),
            c("Troque “fazer o relatório” por “abrir o arquivo e escrever os tópicos principais”.","Replace “write the report” with “open the file and write the main points”."),
            c("Comece pelo menor passo.","Start with the smallest step."),c("Se estiver adiando uma atividade, escreva uma ação tão pequena que seja fácil começar.","If you are putting off an activity, write an action small enough to begin easily."),Action.TASK,
            c("Pergunte o que torna a tarefa difícil de começar: dúvida, tamanho ou distrações.","Ask what makes the task difficult to start: uncertainty, size or distractions."),
            c("Transforme a primeira etapa em uma tarefa concreta e prepare o ambiente.","Turn the first step into a concrete task and prepare your workspace."),
            c("Use uma sessão livre ou um intervalo curto. Se precisar, pare e ajuste o plano.","Use a free session or a short interval. If needed, stop and adjust the plan.")),
        new Guide("consistency","ff_chart",c("Construa consistência","Build consistency"),c("Observe a rotina sem se cobrar perfeição.","Observe your routine without demanding perfection."),
            c("O progresso tem dias diferentes. Use os registros para aprender o que cabe na sua rotina, não para perseguir uma pontuação a qualquer custo.","Progress varies day by day. Use records to learn what fits your routine, not to chase a score at any cost."),
            c("Se a semana foi cheia, escolha uma meta menor para a próxima e preserve o descanso.","If the week was busy, choose a smaller target for next week and protect your rest."),
            c("Constância não exige perfeição.","Consistency does not require perfection."),c("Observe o que funcionou na última semana e adapte a meta à sua disponibilidade real.","Notice what worked last week and adapt your target to your actual availability."),Action.PROGRESS,
            c("Abra Progresso e compare períodos equivalentes usando o filtro.","Open Progress and compare comparable periods using the filter."),
            c("Veja em quais dias focou e quanto tempo investiu, incluindo sessões livres.","See which days you focused and how much time you invested, including free sessions."),
            c("Ajuste o planejamento com base no que aprendeu; dias de descanso também fazem parte da rotina.","Adjust planning based on what you learned; rest days are part of the routine too.")),
        new Guide("app","ff_home",c("Guia do FocusFlow","FocusFlow guide"),c("Conheça o fluxo completo.","Learn the full workflow."),
            c("O FocusFlow separa planejamento, execução e acompanhamento para evitar misturar tudo na mesma tela.","FocusFlow separates planning, execution and review so everything is not mixed on the same screen."),
            c("Crie um objetivo e uma tarefa vinculada, inicie uma sessão pela tarefa e depois consulte o registro em Progresso.","Create a goal and linked task, start a session from the task, then review the record in Progress."),
            c("Planeje, execute e revise.","Plan, act and review."),c("Use Planejar para decidir o próximo passo, Foco para executar e Progresso para aprender com seus registros.","Use Plan to decide your next step, Focus to act and Progress to learn from your records."),Action.PLAN,
            c("Em Planejar, use Criar para nova tarefa ou objetivo. Recolha grupos para navegar melhor.","In Plan, use Create for a new task or goal. Collapse groups for easier navigation."),
            c("Em Foco, escolha uma tarefa, ajuste o temporizador ou selecione Livre. O botão iniciar da tarefa já prepara o vínculo.","In Focus, choose a task, adjust the timer or select Free. The task's start button prepares the link."),
            c("Em Progresso, filtre as sessões e veja tempo investido, calendário e histórico. Sessões livres não contam pomodoros.","In Progress, filter sessions and view time spent, calendar and history. Free sessions do not count pomodoros."),
            c("Em Configurações, personalize o app, faça backup e configure a sincronização com Desktop se desejar.","In Settings, customize the app, make backups and configure Desktop sync if desired.")),
        new Guide("review","ff_history",c("Revisão semanal","Weekly review"),c("Reflita e prepare os próximos dias.","Reflect and prepare for the next few days."),
            c("Reserve um momento para revisar o que aconteceu e escolher as prioridades seguintes. Não há necessidade de concluir tudo antes de replanejar.","Set aside a moment to review what happened and choose your next priorities. You do not need to finish everything before replanning."),
            c("Uma tarefa atrasada pode precisar de um novo prazo, de uma etapa menor ou de uma decisão sobre sua relevância.","An overdue task may need a new due date, a smaller step or a decision about its relevance."),
            c("Revise antes de recomeçar.","Review before restarting."),c("Olhe os registros e as pendências. Escolha o que vale manter, ajustar ou retirar do plano.","Look at your records and pending work. Decide what to keep, adjust or remove from the plan."),Action.REVIEW,
            c("Confira seu período recente em Progresso.","Review your recent period in Progress."),
            c("Revise as pendências, os objetivos e a disponibilidade para a próxima semana.","Review pending work, goals and availability for the next week."),
            c("Escolha as próximas ações e marque os passos da revisão.","Choose next actions and check off the review steps."))
    ));
    static final List<Copy> REVIEW_STEPS=Collections.unmodifiableList(Arrays.asList(
        c("Revisar o tempo e as sessões","Review time and sessions"),
        c("Revisar tarefas pendentes e prazos","Review pending tasks and deadlines"),
        c("Ajustar objetivos e prioridades","Adjust goals and priorities"),
        c("Escolher as próximas ações","Choose next actions")
    ));
    static Guide guide(String id){for(Guide g:GUIDES)if(g.id.equals(id))return g;throw new IllegalArgumentException("Unknown guide: "+id);}
    static Guide daily(LocalDate day){return GUIDES.get((int)Math.floorMod(day.toEpochDay(),(long)GUIDES.size()));}
    static String week(LocalDate day){return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();}
    static int validMask(int mask){return mask&((1<<REVIEW_STEPS.size())-1);}
    static int reviewMask(String savedWeek,int mask,LocalDate day){return week(day).equals(savedWeek)?validMask(mask):0;}
    static int setStep(int mask,int index,boolean checked){
        if(index<0||index>=REVIEW_STEPS.size())throw new IllegalArgumentException("Unknown step");
        return validMask(checked?mask|(1<<index):mask&~(1<<index));
    }
    private MobileLearning(){}
}
