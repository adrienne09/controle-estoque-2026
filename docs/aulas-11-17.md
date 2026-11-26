# Aulas 11 a 17 — Estoque de bebidas

Base: repositório suporteos2026 de Jefferson Passerini, no ZIP fornecido. Os recursos foram adaptados para Bebida e CategoriaBebida; o banco e os contratos anteriores são preservados.

## Mapeamento da implementação

| Aula | Implementação | Evidência executável |
|---|---|---|
| 11 | Lock PESSIMISTIC_WRITE antes de conferir e alterar o saldo; itens por ID crescente; movimentações manuais também protegidas | VendaConcorrenciaTest |
| 12 | ContaAcesso ligada a Pessoa; senha BCrypt com salt; conta bloqueada não autentica | ContaAcessoTest e ContaAcessoSecurityTest |
| 13 | Login pelo AuthenticationManager; JWT HS256 de 30 minutos; emissor, sujeito, expiração, jti, perfis e sessão | ContaAcessoSecurityTest |
| 14 | ROLE_OPERADOR e ROLE_ADMINISTRADOR; autorização HTTP e nos serviços; provisionamento inicial desativado | ContaAcessoSecurityTest e AdministradorInicialServiceTest |
| 15 | Testes de domínio, Mockito, API, integração e concorrência; portão JaCoCo de 70% linhas/40% branches em verify | Suíte Maven e target/site/jacoco/index.html |
| 16 | Refresh opaco com hash SHA-256, rotação única, família, idle timeout, limite absoluto e logout | SessaoRefreshTokenTest e CicloTokenApiTest |
| 17 | Falhas de login por identificador normalizado e hash; bloqueio temporário persistente; eventos sem credenciais | ProtecaoAutenticacaoTest e ProtecaoAutenticacaoApiTest |

O estado final usa JWT. HTTP Basic é uma etapa intermediária da Aula 12, substituída pela Aula 13, conforme a referência.

## Concorrência (Aula 11)

Duas vendas podem ler saldo 5 e tentar retirar 4 cada. Atomicidade, sozinha, apenas garante que cada venda é desfeita por inteiro se falhar; não impede que ambas usem uma leitura antiga.

Dentro da transação, EntityManager.refresh com PESSIMISTIC_WRITE relê e bloqueia a bebida. A segunda transação espera e observa saldo 1 após a primeira confirmar. Assim uma venda finaliza, outra continua aberta e o estoque termina em 1. Ordenar as bebidas pelo ID evita que duas vendas adquiram os mesmos locks em ordem inversa. Consultas comuns não adquirem o lock.

Não há migração da Aula 11 porque a estratégia não cria colunas. A escolha pessimista segue a referência, em vez de introduzir @Version e lógica de repetição. O teste utiliza tarefas independentes e CountDownLatch, e confere resultados e estado persistido. A transação permanece curta, sem chamadas remotas ou interação humana.

## Política de acesso (Aulas 12 a 14)

| Operação | Sem autenticação | OPERADOR | ADMINISTRADOR |
|---|---|---|---|
| Health e documentação em desenvolvimento | Permitida | Permitida | Permitida |
| Login, refresh e logout local | Permitida, com credencial/token no corpo | Permitida | Permitida |
| Consultas e operações de negócio | 401 | Permitida | Permitida |
| Exclusões HTTP DELETE | 401 | 403 | Permitida |
| Criar conta, alterar perfis/status e consultar auditoria | 401 | 403 | Permitida |
| Minha conta, minha senha e logout global | 401 | Permitida | Permitida |

O perfil de acesso não é a função profissional do colaborador. O último administrador ativo não pode ser removido ou bloqueado; um administrador também não remove seu próprio perfil nem bloqueia sua própria conta. Senhas não aparecem nas respostas nem nos eventos.

No ambiente prod o Swagger continua desligado. Rotas desconhecidas são negadas. Em uso fora do ambiente local, o transporte das credenciais e tokens requer HTTPS.

## Configuração e execução

1. Configure os bancos dev e test no .env; nunca aponte DB_TEST_URL para o banco de uso real. No banco de testes, conectado como o usuario DB_TEST_USERNAME, execute `CREATE SCHEMA IF NOT EXISTS estoque_test AUTHORIZATION CURRENT_USER;`. O profile test usa esse esquema exclusivo; DB_TEST_SCHEMA permite escolher outro nome. O usuario deve ser dono do esquema. Isso evita alterar tabelas de public pertencentes a outro usuario.
2. Gere JWT_SECRET com pelo menos 32 bytes aleatórios codificados em Base64.
3. Preencha os campos INITIAL_ADMIN_* e ative INITIAL_ADMIN_ENABLED apenas para o primeiro provisionamento.
4. Inicie com o profile dev e volte INITIAL_ADMIN_ENABLED para false após criar o administrador.
5. Importe a nova coleção Postman, preencha as credenciais administrativas nas variáveis e rode as pastas em ordem.

A API adiciona /api/contas-acesso, /api/autenticacao/login, /refresh, /logout e /logout-todos (sob /api/autenticacao), além de /api/auditoria-seguranca.

As novas migrações são 006-contas-acesso.yaml, 007-sessoes-refresh-token.yaml e 008-auditoria-protecao-autenticacao.yaml. Migrações antigas permanecem intactas para preservar os checksums de bancos existentes. O Hibernate continua em validate, sem H2 ou ddl-auto=update.

## Ciclo de sessão (Aula 16)

O login emite access token e refresh token. Cada refresh válido devolve um novo par e consome o refresh anterior. Reutilizá-lo revoga a família inteira. Logout local revoga uma família; logout global revoga as sessões da conta. Apenas hashes dos refresh tokens são persistidos.

O prazo por inatividade é 30 minutos e o limite absoluto é 8 horas, configuráveis. A expiração absoluta não é estendida pela rotação. Revogar a sessão impede novas renovações; o access token stateless já emitido permanece válido até expirar, inclusive após logout ou alteração de perfil. Essa limitação segue o modelo do curso.

## Auditoria e proteção do login (Aula 17)

Após cinco falhas na janela de 15 minutos, o identificador fica temporariamente bloqueado por 15 minutos. Uma autenticação bem-sucedida limpa as falhas. Conta inexistente, senha incorreta e bloqueio temporário geram a mesma resposta externa 401.

A proteção é persistente, com upsert PostgreSQL e lock para o contador. A auditoria registra tipo, instante, ator/alvo históricos e origem limitada, sem senhas, tokens ou login aberto nas falhas. Os IDs históricos não dependem de chaves estrangeiras para contas. A consulta administrativa aceita paginação e filtros.

Limites conhecidos do exercício: não existe defesa global contra ataque distribuído ou password spraying; a política não é um rate limiter por IP. Retenção/limpeza periódica dos eventos e confiança em proxies precisam de decisões próprias numa implantação real.

## Estratégia de testes e experimentos

Execute `.\mvnw.cmd clean verify` no PowerShell, com PostgreSQL disponível. O relatório fica em target/site/jacoco/index.html. Os testes unitários de domínio não carregam Spring; os testes de integração usam o profile test. A chave presente no profile de testes é pública e exclusiva desse ambiente.

O Maven e o Surefire desativam a telemetria do Liquibase. O agente Mockito é carregado na inicialização da JVM, junto ao JaCoCo, evitando a anexação dinâmica bloqueada neste ambiente Windows. O cabeçalho de emissão JWT declara explicitamente HS256, conforme exigido pelo encoder do Spring Security 6.4.

Experimentos de transferência:
- Concorrência: duas vendas de quantidade 4 disputam saldo 5; conferir exatamente um sucesso e saldo 1.
- Permissões: chamar a mesma exclusão sem token, com OPERADOR e com ADMINISTRADOR; conferir 401, 403 e o resultado de negócio.
- Senhas: conferir hash BCrypt no banco e ausência de senha/hash na resposta.
- Token: usar JWT expirado ou adulterado; conferir 401.
- Sessão: renovar, reutilizar o refresh antigo e tentar renovar o sucessor; conferir revogação da família.
- Login: errar cinco vezes, testar a resposta genérica e a liberação exata do prazo nos testes com relógio controlado.
- Auditoria: operador recebe 403; administrador consulta eventos paginados sem dados secretos.

A cobertura mede caminhos executados, mas não comprova sozinha a qualidade das asserções. O teste concorrente verifica o estado persistido e os testes temporais controlam o relógio, sem sleeps. Não são registrados resultados de execução que não tenham sido observados.

## Versionamento

Os novos recursos estão no diretório de trabalho para revisão. As tags anteriores até aula-10-vendas são preservadas. O marco final sugerido pelo curso é aula-17-auditoria-protecao-autenticacao; só deve ser criado após a validação completa.

## Aula 17 – Variáveis, justificativa e matriz de ameaças

### Variáveis de proteção da autenticação

| Variável | Padrão | Função |
|---|---|---|
| `AUTH_MAX_FAILED_ATTEMPTS` | 5 | Falhas dentro da janela antes de bloquear |
| `AUTH_FAILURE_WINDOW` | PT15M (15 min) | Período em que as falhas são contadas |
| `AUTH_LOCK_DURATION` | PT15M (15 min) | Tempo em que o identificador fica bloqueado |

### Justificativa dos valores

5 tentativas deixam espaço para erro de digitação e limitam força bruta. 15 minutos de bloqueio atrasam o atacante sem travar o usuário legítimo por muito tempo. O bloqueio vale pelo identificador normalizado, não só pela conta. Conta inexistente, senha errada e bloqueio devolvem o mesmo 401.

### Matriz de ameaças

| Ameaça | Defesa | Onde está |
|---|---|---|
| Força bruta de senha | Bloqueio temporário persistente | `ProtecaoAutenticacao*` |
| Descobrir quais usuários existem | Mesmo 401 nos três casos | `ProtecaoAutenticacaoApiTest` |
| Vazamento de credencial em log | Eventos guardam só o hash do identificador | `EventoSeguranca*` |
| Acesso sem permissão | Controle por perfil | Aulas 13 e 14 |
| Falta de rastro | Eventos de segurança e consulta de auditoria | `AuditoriaSegurancaController` |

