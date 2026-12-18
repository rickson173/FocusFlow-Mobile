package io.github.dcckaue.focusflow.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

/** Task models are suggestions, not synchronized tasks. Personal data is saved atomically. */
final class MobileTemplates {
    static final int MAX_PERSONAL=500;
    static final class Template {
        final String id,title,category,description,englishTitle,englishDescription,priority;
        final boolean personal;
        final int target;final String period;
        Template(String id,String title,String category,String description,String englishTitle,String englishDescription,String priority,boolean personal){
            this(id,title,category,description,englishTitle,englishDescription,priority,personal,0,"");
        }
        Template(String id,String title,String category,String description,String enTitle,String enDesc,String priority,boolean personal,int target,String period){
            this.id=id;this.title=title;this.category=category;this.description=description;this.englishTitle=enTitle;this.englishDescription=enDesc;this.priority=priority;this.personal=personal;this.target=target;this.period=period;
        }
        String title(boolean en){return en&&!personal?englishTitle:title;}
        String description(boolean en){return en&&!personal?englishDescription:description;}
        boolean sameContent(Template other){return title.equals(other.title)&&category.equals(other.category)&&description.equals(other.description)&&priority.equals(other.priority)&&target==other.target&&period.equals(other.period);}
    }
    private static Template builtin(int id,String title,String category,String desc,String enTitle,String enDesc){
        return new Template("builtin-"+id,title,category,desc,enTitle,enDesc,"NORMAL",false);
    }
    // Mirrors the desktop task catalog; English strings are display-only.
    static final List<Template> BUILTINS=Collections.unmodifiableList(Arrays.asList(
        builtin(1, "Revisar anotações", "Estudo", "Revisar o conteúdo estudado e destacar dúvidas.", "Review notes", "Review study material and highlight questions."),
        builtin(2, "Resolver exercícios", "Estudo", "Praticar o conteúdo com exercícios.", "Complete exercises", "Practice the material with exercises."),
        builtin(3, "Praticar vocabulário", "Estudo", "Revisar palavras e escrever exemplos.", "Practice vocabulary", "Review words and write examples."),
        builtin(4, "Ler um capítulo", "Leitura", "Ler e registrar os pontos principais.", "Read a chapter", "Read and record key points."),
        builtin(5, "Organizar a semana", "Organização", "Revisar compromissos e definir prioridades.", "Organize the week", "Review commitments and set priorities."),
        builtin(6, "Organizar arquivos", "Organização", "Revisar e organizar documentos e pastas.", "Organize files", "Review and organize documents and folders."),
        builtin(7, "Revisar código", "Tecnologia", "Revisar alterações, testes e documentação.", "Review code", "Review changes, tests and documentation."),
        builtin(8, "Atualizar currículo", "Trabalho", "Revisar experiências, habilidades e projetos.", "Update résumé", "Review experience, skills and projects."),
        builtin(9, "Planejar orçamento", "Finanças", "Conferir despesas e planejar pagamentos.", "Plan a budget", "Review expenses and plan payments."),
        builtin(10, "Organizar ambiente de estudo", "Organização", "Preparar um espaço para a próxima sessão.", "Organize study space", "Prepare a space for the next session."),
        builtin(11, "Planejar o expediente", "Trabalho", "Definir as prioridades do trabalho.", "Plan the workday", "Set work priorities."),
        builtin(12, "Assistir a um filme", "Filmes e séries", "Escolher um filme e reservar um tempo para assistir.", "Watch a movie", "Choose a movie and set aside time to watch it."),
        builtin(13, "Assistir a um episódio", "Filmes e séries", "Continuar uma série de interesse.", "Watch an episode", "Continue a series you enjoy."),
        builtin(14, "Jogar um jogo", "Lazer", "Reservar um momento para jogar.", "Play a game", "Set aside time to play."),
        builtin(15, "Praticar um hobby", "Lazer", "Dedicar tempo a uma atividade prazerosa.", "Practice a hobby", "Spend time on an enjoyable activity."),
        builtin(16, "Fazer uma caminhada", "Bem-estar", "Reservar um momento para caminhar.", "Go for a walk", "Set aside time for a walk."),
        builtin(17, "Praticar desenho", "Criatividade", "Experimentar uma técnica de desenho.", "Practice drawing", "Try a drawing technique."),
        builtin(18, "Escrever uma história", "Criatividade", "Desenvolver uma ideia para uma história.", "Write a story", "Develop an idea for a story."),
        builtin(19, "Preparar reunião", "Trabalho", "Reunir informações e preparar a pauta.", "Prepare a meeting", "Gather information and prepare the agenda."),
        builtin(20, "Responder e-mails", "Trabalho", "Revisar mensagens e responder às pendências.", "Respond to emails", "Review messages and respond to pending items."),
        builtin(21, "Elaborar relatório", "Trabalho", "Organizar dados e redigir o relatório.", "Write a report", "Organize data and draft the report."),
        builtin(22, "Preparar apresentação", "Trabalho", "Estruturar slides e revisar a mensagem.", "Prepare a presentation", "Structure slides and review the message."),
        builtin(23, "Prospectar clientes", "Trabalho", "Pesquisar oportunidades e preparar contatos.", "Find potential clients", "Research opportunities and prepare contacts."),
        builtin(24, "Revisar entregas", "Trabalho", "Conferir qualidade e próximos passos.", "Review deliverables", "Check quality and next steps."),
        builtin(25, "Atualizar portfólio", "Trabalho", "Selecionar trabalhos e atualizar descrições.", "Update your portfolio", "Select work and update descriptions."),
        builtin(26, "Fazer resumo", "Estudo", "Sintetizar os principais conceitos.", "Write a summary", "Summarize the main concepts."),
        builtin(27, "Criar flashcards", "Estudo", "Transformar conceitos em perguntas e respostas.", "Create flashcards", "Turn concepts into questions and answers."),
        builtin(28, "Fazer simulado", "Estudo", "Resolver questões e revisar erros.", "Take a practice test", "Answer questions and review mistakes."),
        builtin(29, "Assistir videoaula", "Estudo", "Acompanhar a aula e anotar dúvidas.", "Watch a video lesson", "Follow the lesson and note questions."),
        builtin(30, "Revisar erros", "Estudo", "Identificar dificuldades e praticar novamente.", "Review mistakes", "Identify difficulties and practice again."),
        builtin(31, "Pesquisar tema", "Estudo", "Consultar materiais e registrar fontes.", "Research a topic", "Consult materials and record sources."),
        builtin(32, "Preparar trabalho escolar", "Estudo", "Organizar pesquisa e desenvolver o conteúdo.", "Prepare a school assignment", "Organize research and develop the content."),
        builtin(33, "Jogar com amigos", "Lazer", "Reservar tempo para uma partida.", "Play with friends", "Set aside time for a game."),
        builtin(34, "Montar quebra-cabeça", "Lazer", "Avançar em um quebra-cabeça.", "Put together a puzzle", "Make progress on a puzzle."),
        builtin(35, "Ouvir música", "Lazer", "Explorar um álbum ou playlist.", "Listen to music", "Explore an album or playlist."),
        builtin(36, "Planejar passeio", "Lazer", "Escolher uma atividade de lazer.", "Plan an outing", "Choose a leisure activity."),
        builtin(37, "Praticar jardinagem", "Lazer", "Cuidar das plantas e do jardim.", "Practice gardening", "Care for plants and the garden."),
        builtin(38, "Conhecer um jogo novo", "Lazer", "Experimentar um jogo de interesse.", "Try a new game", "Explore a game of interest."),
        builtin(39, "Montar coleção", "Lazer", "Organizar e apreciar itens de uma coleção.", "Build a collection", "Organize and enjoy items in a collection."),
        builtin(40, "Organizar lista de filmes", "Filmes e séries", "Selecionar títulos para assistir.", "Organize a movie list", "Select titles to watch."),
        builtin(41, "Assistir documentário", "Filmes e séries", "Escolher um tema de interesse.", "Watch a documentary", "Choose a topic of interest."),
        builtin(42, "Escrever resenha", "Filmes e séries", "Registrar impressões sobre uma obra.", "Write a review", "Record impressions of a work."),
        builtin(43, "Assistir anime", "Filmes e séries", "Escolher um episódio ou filme de animação.", "Watch anime", "Choose an animated episode or movie."),
        builtin(44, "Conhecer cinema brasileiro", "Filmes e séries", "Selecionar uma produção nacional.", "Explore Brazilian cinema", "Select a Brazilian production."),
        builtin(45, "Pesquisar diretor", "Filmes e séries", "Conhecer a filmografia de um diretor.", "Research a director", "Explore a director's filmography."),
        builtin(46, "Planejar sessão de cinema", "Filmes e séries", "Escolher filme e horário.", "Plan a movie night", "Choose a movie and time."),
        builtin(47, "Resolver desafio de código", "Tecnologia", "Praticar lógica com um problema.", "Solve a coding challenge", "Practice logic with a problem."),
        builtin(48, "Escrever testes", "Tecnologia", "Criar e executar testes do projeto.", "Write tests", "Create and run project tests."),
        builtin(49, "Refatorar código", "Tecnologia", "Melhorar organização e legibilidade.", "Refactor code", "Improve organization and readability."),
        builtin(50, "Estudar documentação", "Tecnologia", "Consultar documentação e experimentar exemplos.", "Study documentation", "Read documentation and try examples."),
        builtin(51, "Corrigir um bug", "Tecnologia", "Investigar e testar uma correção.", "Fix a bug", "Investigate and test a fix."),
        builtin(52, "Atualizar README", "Tecnologia", "Melhorar instruções e exemplos.", "Update the README", "Improve instructions and examples."),
        builtin(53, "Estudar Linux", "Tecnologia", "Praticar comandos em ambiente seguro.", "Study Linux", "Practice commands in a safe environment."),
        builtin(54, "Contribuir com Open Source", "Tecnologia", "Identificar uma contribuição e preparar alterações.", "Contribute to open source", "Identify a contribution and prepare changes."),
        builtin(55, "Ler um artigo", "Leitura", "Ler e destacar ideias principais.", "Read an article", "Read and highlight key ideas."),
        builtin(56, "Fazer fichamento", "Leitura", "Registrar referências e conceitos.", "Make reading notes", "Record references and concepts."),
        builtin(57, "Organizar lista de livros", "Leitura", "Escolher próximas leituras.", "Organize a reading list", "Choose upcoming books."),
        builtin(58, "Revisar anotações de leitura", "Leitura", "Retomar ideias marcadas.", "Review reading notes", "Revisit highlighted ideas."),
        builtin(59, "Ler poesia", "Leitura", "Explorar poemas e autores.", "Read poetry", "Explore poems and authors."),
        builtin(60, "Escrever resenha de livro", "Leitura", "Registrar uma avaliação pessoal.", "Write a book review", "Record a personal assessment."),
        builtin(61, "Ler conto", "Leitura", "Reservar tempo para uma narrativa curta.", "Read a short story", "Set aside time for a short narrative."),
        builtin(62, "Pesquisar um autor", "Leitura", "Conhecer obras e contexto.", "Research an author", "Explore works and context."),
        builtin(63, "Planejar o dia", "Organização", "Revisar agenda e escolher prioridades.", "Plan the day", "Review the schedule and choose priorities."),
        builtin(64, "Revisar calendário", "Organização", "Conferir compromissos e prazos.", "Review the calendar", "Check appointments and deadlines."),
        builtin(65, "Limpar caixa de entrada", "Organização", "Organizar mensagens e pendências.", "Clear the inbox", "Organize messages and pending items."),
        builtin(66, "Organizar documentos", "Organização", "Classificar documentos importantes.", "Organize documents", "Sort important documents."),
        builtin(67, "Organizar mesa", "Organização", "Preparar o espaço de trabalho.", "Organize the desk", "Prepare the workspace."),
        builtin(68, "Fazer checklist de viagem", "Organização", "Listar itens e preparativos.", "Make a travel checklist", "List items and preparations."),
        builtin(69, "Revisar metas", "Organização", "Avaliar avanços e próximos passos.", "Review goals", "Evaluate progress and next steps."),
        builtin(70, "Praticar alongamento", "Bem-estar", "Reservar tempo para movimentos confortáveis.", "Practice stretching", "Set aside time for comfortable movement."),
        builtin(71, "Meditar", "Bem-estar", "Fazer uma prática de atenção tranquila.", "Meditate", "Practice mindful attention."),
        builtin(72, "Escrever diário", "Bem-estar", "Registrar pensamentos e experiências.", "Write in a journal", "Record thoughts and experiences."),
        builtin(73, "Preparar refeições", "Bem-estar", "Organizar ingredientes e refeições.", "Prepare meals", "Organize ingredients and meals."),
        builtin(74, "Planejar descanso", "Bem-estar", "Reservar pausas e tempo livre.", "Plan rest", "Schedule breaks and free time."),
        builtin(75, "Praticar atividade física", "Bem-estar", "Escolher uma atividade adequada à rotina.", "Exercise", "Choose an activity that suits your routine."),
        builtin(76, "Organizar rotina de sono", "Bem-estar", "Planejar horários e hábitos de descanso.", "Organize your sleep routine", "Plan sleep times and habits."),
        builtin(77, "Conferir despesas", "Finanças", "Revisar gastos registrados.", "Review expenses", "Review recorded spending."),
        builtin(78, "Organizar contas a pagar", "Finanças", "Listar vencimentos e valores.", "Organize bills", "List payment dates and amounts."),
        builtin(79, "Revisar assinaturas", "Finanças", "Conferir serviços recorrentes.", "Review subscriptions", "Check recurring services."),
        builtin(80, "Atualizar planilha financeira", "Finanças", "Registrar receitas e despesas.", "Update a budget spreadsheet", "Record income and expenses."),
        builtin(81, "Organizar comprovantes", "Finanças", "Classificar recibos e documentos.", "Organize receipts", "Sort receipts and documents."),
        builtin(82, "Comparar preços", "Finanças", "Pesquisar alternativas antes de uma compra.", "Compare prices", "Research alternatives before buying."),
        builtin(83, "Estudar educação financeira", "Finanças", "Revisar conceitos de orçamento.", "Study financial literacy", "Review budgeting concepts."),
        builtin(84, "Esboçar uma ideia", "Criatividade", "Registrar e desenvolver um conceito.", "Sketch an idea", "Record and develop a concept."),
        builtin(85, "Praticar fotografia", "Criatividade", "Experimentar composição e iluminação.", "Practice photography", "Experiment with composition and lighting."),
        builtin(86, "Editar um vídeo", "Criatividade", "Organizar e editar material gravado.", "Edit a video", "Organize and edit recorded footage."),
        builtin(87, "Praticar instrumento", "Criatividade", "Revisar técnica e repertório.", "Practice an instrument", "Review technique and repertoire."),
        builtin(88, "Criar uma ilustração", "Criatividade", "Desenvolver uma ideia visual.", "Create an illustration", "Develop a visual idea."),
        builtin(89, "Escrever poema", "Criatividade", "Experimentar ritmo e linguagem.", "Write a poem", "Experiment with rhythm and language."),
        builtin(90, "Criar roteiro", "Criatividade", "Estruturar cenas e narrativa.", "Create a script", "Structure scenes and narrative.")
    ));
    static final List<Template> GOALS=Collections.unmodifiableList(Arrays.asList(
        new Template("goal-1", "Estudar inglês", "Estudo", "Praticar leitura, vocabulário e conversação.", "Study English", "Practice reading, vocabulary and conversation.", "NORMAL", false, 15, "WEEKLY"),
        new Template("goal-2", "Aprender programação", "Tecnologia", "Estudar conceitos e desenvolver projetos.", "Learn programming", "Study concepts and build projects.", "NORMAL", false, 10, "WEEKLY"),
        new Template("goal-3", "Manter rotina de leitura", "Leitura", "Reservar tempo para leitura.", "Maintain a reading routine", "Set aside time for reading.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-4", "Estudar para concurso", "Estudo", "Revisar conteúdos e resolver questões.", "Study for a civil service exam", "Review topics and answer practice questions.", "NORMAL", false, 15, "WEEKLY"),
        new Template("goal-5", "Desenvolver projeto pessoal", "Tecnologia", "Avançar regularmente no projeto.", "Develop a personal project", "Make regular progress on the project.", "NORMAL", false, 8, "WEEKLY"),
        new Template("goal-6", "Revisar conteúdos", "Estudo", "Reforçar o aprendizado diariamente.", "Review study material", "Reinforce learning daily.", "NORMAL", false, 1, "DAILY"),
        new Template("goal-7", "Estudar para certificação", "Trabalho", "Organizar estudo e prática para a prova.", "Study for certification", "Organize study and practice for the exam.", "NORMAL", false, 20, "MONTHLY"),
        new Template("goal-8", "Aprender uma habilidade", "Bem-estar", "Praticar uma habilidade escolhida.", "Learn a skill", "Practice a chosen skill.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-9", "Avançar projetos de trabalho", "Trabalho", "Reservar sessões para projetos profissionais.", "Advance work projects", "Set aside sessions for professional projects.", "NORMAL", false, 10, "WEEKLY"),
        new Template("goal-10", "Explorar filmes e séries", "Filmes e séries", "Reservar tempo para assistir a obras de interesse.", "Explore movies and series", "Set aside time to watch works of interest.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-11", "Dedicar tempo ao lazer", "Lazer", "Reservar tempo livre para atividades escolhidas.", "Make time for leisure", "Reserve free time for chosen activities.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-12", "Organizar a rotina", "Organização", "Planejar e revisar compromissos.", "Organize your routine", "Plan and review commitments.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-13", "Revisar finanças pessoais", "Finanças", "Acompanhar orçamento e despesas.", "Review personal finances", "Track budget and expenses.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-14", "Praticar atividades criativas", "Criatividade", "Reservar tempo para arte, música ou escrita.", "Practice creative activities", "Set aside time for art, music or writing.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-15", "Melhorar habilidades profissionais", "Trabalho", "Praticar competências relevantes para o trabalho.", "Improve professional skills", "Practice skills relevant to work.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-16", "Avançar na carreira", "Trabalho", "Pesquisar oportunidades e desenvolver competências.", "Advance your career", "Research opportunities and develop skills.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-17", "Preparar reuniões da semana", "Trabalho", "Reservar tempo para planejar reuniões.", "Prepare the week's meetings", "Set aside time to plan meetings.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-18", "Desenvolver comunicação profissional", "Trabalho", "Praticar escrita e apresentações.", "Develop professional communication", "Practice writing and presentations.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-19", "Organizar demandas profissionais", "Trabalho", "Revisar prioridades e pendências.", "Organize work demands", "Review priorities and pending items.", "NORMAL", false, 1, "DAILY"),
        new Template("goal-20", "Construir portfólio profissional", "Trabalho", "Documentar projetos e resultados.", "Build a professional portfolio", "Document projects and results.", "NORMAL", false, 6, "MONTHLY"),
        new Template("goal-21", "Estudar matemática", "Estudo", "Praticar teoria e exercícios.", "Study mathematics", "Practice theory and exercises.", "NORMAL", false, 8, "WEEKLY"),
        new Template("goal-22", "Aprender espanhol", "Estudo", "Praticar compreensão e conversação.", "Learn Spanish", "Practice comprehension and conversation.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-23", "Estudar para o ENEM", "Estudo", "Distribuir sessões entre as matérias.", "Study for the ENEM", "Distribute sessions across subjects.", "NORMAL", false, 15, "WEEKLY"),
        new Template("goal-24", "Preparar provas da faculdade", "Estudo", "Revisar conteúdos e resolver questões.", "Prepare for college exams", "Review topics and answer questions.", "NORMAL", false, 10, "WEEKLY"),
        new Template("goal-25", "Praticar redação", "Estudo", "Escrever e revisar textos.", "Practice essay writing", "Write and revise texts.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-26", "Revisar com flashcards", "Estudo", "Revisar conceitos regularmente.", "Review with flashcards", "Review concepts regularly.", "NORMAL", false, 1, "DAILY"),
        new Template("goal-27", "Explorar jogos novos", "Lazer", "Reservar sessões para conhecer jogos.", "Explore new games", "Reserve sessions to explore games.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-28", "Praticar jardinagem", "Lazer", "Cuidar das plantas regularmente.", "Practice gardening", "Care for plants regularly.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-29", "Explorar música", "Lazer", "Conhecer artistas e álbuns.", "Explore music", "Discover artists and albums.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-30", "Reservar tempo para hobbies", "Lazer", "Escolher atividades prazerosas.", "Make time for hobbies", "Choose enjoyable activities.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-31", "Planejar lazer no fim de semana", "Lazer", "Organizar atividades de descanso.", "Plan weekend leisure", "Organize activities for relaxation.", "NORMAL", false, 1, "WEEKLY"),
        new Template("goal-32", "Desenvolver habilidade em jogos", "Lazer", "Praticar de forma equilibrada.", "Develop gaming skills", "Practice in a balanced way.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-33", "Acompanhar uma série", "Filmes e séries", "Reservar sessões para acompanhar episódios.", "Follow a series", "Reserve sessions to watch episodes.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-34", "Explorar cinema brasileiro", "Filmes e séries", "Conhecer produções nacionais.", "Explore Brazilian cinema", "Discover Brazilian productions.", "NORMAL", false, 4, "MONTHLY"),
        new Template("goal-35", "Assistir documentários", "Filmes e séries", "Explorar temas por meio de documentários.", "Watch documentaries", "Explore topics through documentaries.", "NORMAL", false, 4, "MONTHLY"),
        new Template("goal-36", "Conhecer clássicos do cinema", "Filmes e séries", "Selecionar filmes de diferentes épocas.", "Discover classic movies", "Select films from different eras.", "NORMAL", false, 4, "MONTHLY"),
        new Template("goal-37", "Explorar animes", "Filmes e séries", "Reservar tempo para obras de animação.", "Explore anime", "Choose animated works.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-38", "Estudar linguagem cinematográfica", "Filmes e séries", "Observar narrativa, fotografia e montagem.", "Study film language", "Observe narrative, photography and editing.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-39", "Estudar Java", "Tecnologia", "Praticar fundamentos e projetos Java.", "Study Java", "Practice Java fundamentals and projects.", "NORMAL", false, 10, "WEEKLY"),
        new Template("goal-40", "Aprender desenvolvimento web", "Tecnologia", "Estudar e construir interfaces e APIs.", "Learn web development", "Study and build interfaces and APIs.", "NORMAL", false, 8, "WEEKLY"),
        new Template("goal-41", "Estudar redes de computadores", "Tecnologia", "Revisar conceitos e praticar laboratórios.", "Study computer networks", "Review concepts and practice labs.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-42", "Aprender Docker", "Tecnologia", "Praticar containers e imagens.", "Learn Docker", "Practice containers and images.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-43", "Contribuir com Open Source", "Tecnologia", "Reservar sessões para contribuições.", "Contribute to open source", "Set aside sessions for contributions.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-44", "Estudar algoritmos", "Tecnologia", "Resolver problemas e revisar soluções.", "Study algorithms", "Solve problems and review solutions.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-45", "Ler ficção", "Leitura", "Reservar tempo para romances e contos.", "Read fiction", "Set aside time for novels and short stories.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-46", "Ler livros técnicos", "Leitura", "Estudar capítulos e aplicar conceitos.", "Read technical books", "Study chapters and apply concepts.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-47", "Explorar literatura brasileira", "Leitura", "Conhecer autores e obras nacionais.", "Explore Brazilian literature", "Discover Brazilian authors and works.", "NORMAL", false, 4, "MONTHLY"),
        new Template("goal-48", "Ler em outro idioma", "Leitura", "Praticar compreensão por meio de textos.", "Read in another language", "Practice comprehension through texts.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-49", "Manter diário de leitura", "Leitura", "Registrar impressões sobre leituras.", "Keep a reading journal", "Record impressions about your reading.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-50", "Explorar artigos científicos", "Leitura", "Ler e sintetizar pesquisas de interesse.", "Explore scientific articles", "Read and summarize research of interest.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-51", "Planejar a semana", "Organização", "Revisar compromissos e prioridades.", "Plan the week", "Review commitments and priorities.", "NORMAL", false, 1, "WEEKLY"),
        new Template("goal-52", "Manter organização digital", "Organização", "Organizar arquivos e mensagens.", "Maintain digital organization", "Organize files and messages.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-53", "Revisar objetivos pessoais", "Organização", "Avaliar progresso e ajustar planos.", "Review personal goals", "Assess progress and adjust plans.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-54", "Organizar a casa", "Organização", "Dividir atividades de organização.", "Organize your home", "Divide organization activities into steps.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-55", "Planejar o dia seguinte", "Organização", "Reservar tempo para definir prioridades.", "Plan the next day", "Set aside time to define priorities.", "NORMAL", false, 1, "DAILY"),
        new Template("goal-56", "Revisar projetos pessoais", "Organização", "Acompanhar pendências e próximos passos.", "Review personal projects", "Track pending items and next steps.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-57", "Manter rotina de caminhada", "Bem-estar", "Reservar tempo para caminhadas adequadas à rotina.", "Maintain a walking routine", "Set aside time for walks that suit your routine.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-58", "Praticar atenção plena", "Bem-estar", "Reservar tempo para meditação ou reflexão.", "Practice mindfulness", "Set aside time for meditation or reflection.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-59", "Cuidar da rotina pessoal", "Bem-estar", "Organizar hábitos e momentos de descanso.", "Care for your personal routine", "Organize habits and moments of rest.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-60", "Manter diário pessoal", "Bem-estar", "Escrever e refletir regularmente.", "Keep a personal journal", "Write and reflect regularly.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-61", "Planejar refeições da semana", "Bem-estar", "Organizar refeições conforme preferências.", "Plan weekly meals", "Organize meals according to preferences.", "NORMAL", false, 1, "WEEKLY"),
        new Template("goal-62", "Reservar tempo ao ar livre", "Bem-estar", "Planejar atividades ao ar livre.", "Make time outdoors", "Plan outdoor activities.", "NORMAL", false, 2, "WEEKLY"),
        new Template("goal-63", "Acompanhar orçamento", "Finanças", "Revisar receitas e despesas regularmente.", "Track your budget", "Review income and expenses regularly.", "NORMAL", false, 1, "WEEKLY"),
        new Template("goal-64", "Estudar finanças pessoais", "Finanças", "Aprender conceitos de planejamento financeiro.", "Study personal finance", "Learn financial planning concepts.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-65", "Organizar documentos financeiros", "Finanças", "Manter comprovantes e registros em ordem.", "Organize financial documents", "Keep receipts and records in order.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-66", "Planejar compras", "Finanças", "Pesquisar e organizar compras previstas.", "Plan purchases", "Research and organize planned purchases.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-67", "Revisar despesas recorrentes", "Finanças", "Avaliar serviços e contas periódicas.", "Review recurring expenses", "Review recurring services and bills.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-68", "Planejar objetivos financeiros", "Finanças", "Reservar tempo para revisar planos pessoais.", "Plan financial goals", "Set aside time to review personal plans.", "NORMAL", false, 2, "MONTHLY"),
        new Template("goal-69", "Aprender desenho", "Criatividade", "Praticar técnicas de desenho.", "Learn drawing", "Practice drawing techniques.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-70", "Praticar música", "Criatividade", "Reservar sessões para instrumento ou composição.", "Practice music", "Reserve sessions for an instrument or composition.", "NORMAL", false, 5, "WEEKLY"),
        new Template("goal-71", "Desenvolver escrita criativa", "Criatividade", "Escrever e revisar textos autorais.", "Develop creative writing", "Write and revise original texts.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-72", "Aprender fotografia", "Criatividade", "Praticar enquadramento e iluminação.", "Learn photography", "Practice framing and lighting.", "NORMAL", false, 3, "WEEKLY"),
        new Template("goal-73", "Desenvolver projeto artístico", "Criatividade", "Avançar em uma criação pessoal.", "Develop an art project", "Make progress on a creative project.", "NORMAL", false, 4, "WEEKLY"),
        new Template("goal-74", "Aprender edição de vídeo", "Criatividade", "Experimentar técnicas de edição.", "Learn video editing", "Experiment with editing techniques.", "NORMAL", false, 3, "WEEKLY")
    ));
    private final Path file;private final boolean goals;
    MobileTemplates(Path file){this(file,false);}
    MobileTemplates(Path file,boolean goals){this.file=file;this.goals=goals;}
    static List<Template> builtins(boolean goals){return goals?GOALS:BUILTINS;}

    List<Template> load() throws IOException {
        List<Template> out=new ArrayList<>();
        if(Files.notExists(file))return out;
        Properties p=new Properties();
        try(InputStream in=Files.newInputStream(file)){p.load(in);}
        catch(IllegalArgumentException e){throw new IOException("Invalid models",e);}
        try{
            if(!"1".equals(p.getProperty("format")))throw new IllegalArgumentException("format");
            int count=Integer.parseInt(p.getProperty("count"));
            if(count<0||count>MAX_PERSONAL)throw new IllegalArgumentException("count");
            Set<String> ids=new HashSet<>();
            for(int i=0;i<count;i++){
                String k=i+".";
                String id=UUID.fromString(p.getProperty(k+"id")).toString();
                if(!ids.add(id))throw new IllegalArgumentException("duplicate id");
                out.add(goals?personalGoal(id,p.getProperty(k+"title"),p.getProperty(k+"category"),p.getProperty(k+"description"),Integer.parseInt(p.getProperty(k+"target")),p.getProperty(k+"period")):personal(id,p.getProperty(k+"title"),p.getProperty(k+"category"),p.getProperty(k+"description"),p.getProperty(k+"priority")));
            }
        }catch(RuntimeException e){throw new IOException("Invalid personal models",e);}
        return out;
    }
    private static Template personal(String id,String title,String category,String description,String priority){
        if(title==null||title.trim().isEmpty()||title.trim().length()>120||category==null||category.trim().isEmpty()||category.length()>80||description==null||description.length()>2000||!Arrays.asList(MobilePlanning.PRIORITIES).contains(priority))throw new IllegalArgumentException("Invalid model fields");
        return new Template(id,title.trim(),category,description.trim(),"","",priority,true);
    }
    boolean add(String title,String category,String description,String priority)throws IOException{
        if(goals)throw new IllegalStateException("Goal model store");
        return addTemplate(personal(UUID.randomUUID().toString(),title,category,description,priority));
    }
    private static Template personalGoal(String id,String title,String category,String description,int target,String period){
        Template base=personal(id,title,category,description,"NORMAL");
        if(target<1||target>200||!Arrays.asList(MobilePlanning.PERIODS).contains(period))throw new IllegalArgumentException("Invalid goal model");
        return new Template(id,base.title,base.category,base.description,"","","NORMAL",true,target,period);
    }
    boolean addGoal(String title,String category,String description,int target,String period)throws IOException{
        if(!goals)throw new IllegalStateException("Task model store");
        return addTemplate(personalGoal(UUID.randomUUID().toString(),title,category,description,target,period));
    }
    private boolean addTemplate(Template next)throws IOException{
        List<Template> rows=load();
        for(Template t:rows)if(t.sameContent(next))return false;
        if(rows.size()>=MAX_PERSONAL)throw new IOException("Model limit");
        rows.add(next);save(rows);return true;
    }
    boolean remove(String id)throws IOException{
        List<Template> rows=load();
        if(!rows.removeIf(t->t.id.equals(id)))return false;
        save(rows);return true;
    }
    private void save(List<Template> rows)throws IOException{
        Properties p=new Properties();p.setProperty("format","1");p.setProperty("count",Integer.toString(rows.size()));
        for(int i=0;i<rows.size();i++){
            Template t=rows.get(i);String k=i+".";
            p.setProperty(k+"id",t.id);p.setProperty(k+"title",t.title);p.setProperty(k+"description",t.description);p.setProperty(k+"category",t.category);p.setProperty(k+"priority",t.priority);if(goals){p.setProperty(k+"target",Integer.toString(t.target));p.setProperty(k+"period",t.period);}
        }
        Path parent=file.toAbsolutePath().getParent();Files.createDirectories(parent);
        Path tmp=Files.createTempFile(parent,"ff-models-",".tmp");
        try{
            try(OutputStream out=Files.newOutputStream(tmp)){p.store(out,"FocusFlow Mobile task models");}
            try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    static List<Template> search(List<Template> personal,boolean personalOnly,String selectedCategory,String query,Function<String,String> resolve,Function<String,String> categoryLabel){
        return search(personal,personalOnly,selectedCategory,query,resolve,categoryLabel,false);
    }
    static List<Template> search(List<Template> personal,boolean personalOnly,String selectedCategory,String query,Function<String,String> resolve,Function<String,String> categoryLabel,boolean goals){
        List<Template> all=new ArrayList<>(personal);
        if(!personalOnly)all.addAll(builtins(goals));
        String q=MobilePlanning.normalize(query);List<Template> out=new ArrayList<>();
        for(Template t:all){
            if(!selectedCategory.isEmpty()&&!resolve.apply(selectedCategory).equals(resolve.apply(t.category)))continue;
            String hay=t.title+" "+t.description+" "+t.englishTitle+" "+t.englishDescription+" "+t.category+" "+categoryLabel.apply(t.category);
            if(MobilePlanning.normalize(hay).contains(q))out.add(t);
        }
        return out;
    }
}
