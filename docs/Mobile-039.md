# Mobile 039
- compileSdk e targetSdk 36; minSdk 26 e applicationId preservados.
- Workflow instala SDK 36. Copiar docs/Release-Mobile.yml para .github/workflows/release.yml.
- Builds debug DEV nao consultam releases publicas; builds oficiais verificam automaticamente quando visiveis e sem sessao ativa.
- Download interno com progresso, limite de tamanho, SHA256SUMS.txt, certificado oficial fixado, package e versao verificados; Android confirma instalacao via FileProvider. Sem desinstalacao automatica.
- APK oficial deve usar a chave existente. APK debug pode ter assinatura diferente: exportar e conferir backup antes de qualquer troca. Nao guardar chaves ou senhas no Git.
- Testar workflow manual em main com version 1.0.3 antes de criar tag v1.0.3. Workflow manual gera artefato sem publicar. Depois gerar v1.0.4 para testar update real.
- Validacao local: testes Java puros e sintaxe; build Android e instalacao ainda precisam de teste no Windows/CI.
