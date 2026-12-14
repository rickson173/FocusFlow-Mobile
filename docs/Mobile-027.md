# FocusFlow Mobile 027 — Mesclar, sobrescrever e Dump local

Pré-requisito Mobile 026; protocolo compatível com Desktop 095. Não altera Gradle nem a versão do banco.

## Primeira troca de dados
- Após autorizar um novo PC (inclusive novo pareamento com PC conhecido), uma marca persistida no banco bloqueia o job de sincronização normal, inclusive em segundo plano, até a incorporação da cópia completa.
- Se houver registros ativos, escolher Mesclar ou Sobrescrever. Se vazio, baixa a cópia automaticamente. Cancelar pausa a sincronização; reativar ou usar Gerenciar > Baixar cópia completa do PC para escolher novamente.
- Mesclar preserva registros ativos do celular e acrescenta os do PC, sem duplicar IDs iguais. Para tarefas/objetivos com mesmo ID e conteúdo diferente, prevalece o celular (aviso na escolha). Sessões concluídas com mesmo ID e conteúdo divergente impedem a mesclagem, sem alterar os dados. Exclusões antigas locais não são propagadas nesse procedimento. Sessões concluídas exclusivas do celular são enviadas como BASELINE, formato já reconhecido no Desktop 095.
- Sobrescrever exige confirmação adicional. Substitui os registros ativos; o diário antigo é preservado e o cursor avança para não reenviar as alterações locais anteriores. Não remove dados já recebidos pelo PC.
- A cópia é verificada antes da incorporação. Cópia, novos eventos locais, cursores e marca de escolha são gravados na mesma transação. Encerre o foco nos dois aparelhos e aguarde as pendências do PC antes da operação. Falhas pausam a troca e mantêm dados anteriores.
- O fluxo de restauração/limpeza global já existente continua separado.

## Dump
Ajustes > Backup local > Gerar Dump. Android 10+ usa MediaStore Downloads, sem permissão de armazenamento ampla; Android 7–9 abre o seletor do sistema (escolha Downloads). Nome com data, hora e sufixo único. ZIP com manifesto e registros ativos (tarefas, objetivos, histórico e foco se houver), em JSON com IDs e versões. Não contém credenciais de pareamento, diário integral ou preferências de interface. É uma exportação local portátil; a importação/restauração do Dump ainda não foi implementada. O arquivo não é criptografado: mantenha-o privado.

## Validação
Compilação isolada das classes MobileDatabase, MobileSyncJob, MobileMerge e MobileDump com assinaturas Android de teste; análise sintática do MainActivity. 14 asserções Java (mesclagem, ordem de dependências, deduplicação, colisão de sessões, evento BASELINE e exportação) e 6 asserções ZIP/JSON. Não houve build completo do APK, teste MediaStore em dispositivo físico nem teste integrado com o banco Desktop real.
