# FocusFlow Mobile 026 — desconexão e limpeza local

Base: Mobile 025. Compatível com Desktop 095; sem alteração de Gradle, protocolo ou esquema SQLite.

- O encerramento TLS é despachado para uma thread dedicada. A referência ao canal é removida e a geração invalidada imediatamente; nenhuma espera pelo fechamento ocorre na interface. A sincronização verifica o cancelamento antes de continuar páginas, aplicações e envios.
- A descoberta UDP abre e fecha o responder fora da thread principal. Resultados atrasados são ignorados após desconexão.
- Esquecer computador e limpar dados agora pausam a sincronização, aguardam a operação atual liberar o bloqueio e executam credenciais/limpeza em thread de trabalho. Uma caixa de progresso bloqueia a edição; o banco da limpeza é aberto no worker e mantém a transação do update 025.
- Ao esquecer, tarefas/objetivos/histórico permanecem; a autorização remota antiga não é revogada automaticamente. O vínculo histórico do banco com o PC é mantido para impedir upload silencioso a outro computador. Ao limpar somente o celular, esse vínculo também é apagado e a identidade local é renovada.
- A central mostra explicitamente “Desconectado · nenhum computador vinculado”; o cabeçalho indica “Modo local” e há confirmação da operação. Respostas de sincronização antigas não sobrescrevem esse estado.

Validação: compilação isolada de transporte com assinaturas Android simuladas; 10 verificações em conexão TLS loopback (desconexão assíncrona, invalidação e reconexão), 7 verificações SQLite de transação/rollback; sintaxe Java e ZIP conferidos. APK e execução real no Android ainda não testados. StrictMode continua habilitado, sem permitir rede na UI.
