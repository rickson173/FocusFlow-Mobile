# FocusFlow Mobile 025

Base: Mobile 024. Desktop 095 permanece compatível.

## Uso independente
Em Ajustes > Limpeza de dados, é possível limpar exclusivamente o celular sem computador ou rede. Se estiver pareado, escolha o alcance da limpeza. A opção local desativa a sincronização, apaga a credencial local e, em uma transação SQLite, remove os dados ativos, diário, recebidos e metadados de sincronização. A identidade nova evita colisão de sequências com o antigo computador. Os temas, preferências e durações locais são mantidos. O PC não é modificado; a autorização antiga pode permanecer na lista dele até ser removida. Se conectar novamente ao PC, será uma nova conexão e a cópia dele poderá voltar ao celular.

A limpeza global continua dependendo da autorização no PC. Se uma troca estiver em andamento, o app pausa a rede e aguarda o bloqueio local; se não conseguir liberar em 20 segundos, solicita nova tentativa, sem apagar o banco. Se a credencial local for removida mas a transação falhar, os dados permanecem e a sincronização fica pausada.

## Iniciar foco
Objetivo vem primeiro. Exibe apenas objetivos ativos e tarefas pendentes vinculadas ao objetivo selecionado. Sem objetivo mostra somente tarefas sem vínculo. Sem tarefa continua disponível. O descanso não requer seleção. O app revalida a seleção antes de iniciar.

## Validação
13 verificações Java das regras de seleção e 7 verificações SQLite com o esquema e comandos reais, incluindo rollback. Classes de dados compiladas com stubs de assinaturas Android; sintaxe de MainActivity verificada. APK e teste visual em dispositivo real não executados neste ambiente.
