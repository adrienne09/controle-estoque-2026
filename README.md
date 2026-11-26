# Estoque 2026

API REST de controle de estoque de bebidas, com vendas, desenvolvida na disciplina de Programação do curso de Sistemas de Informação.

O sistema cadastra categorias, bebidas e fornecedores, controla entradas e saídas de estoque e registra vendas para clientes, feitas por colaboradores. O acesso é protegido por login com JWT e perfis de usuário.

## Sumário

- [Tecnologias](#tecnologias)
- [Domínio](#domínio)
- [Como rodar](#como-rodar)
- [Aulas](#aulas)
- [Endpoints principais](#endpoints-principais)
- [Segurança](#segurança)
- [Testes e cobertura](#testes-e-cobertura)
- [Postman e Swagger](#postman-e-swagger)
- [Tags do Git](#tags-do-git)

## Tecnologias

- Java 21
- Spring Boot 3.4.2 (Web, Validation, Data JPA)
- PostgreSQL
- Liquibase
- Spring Security com OAuth2 Resource Server (JWT)
- springdoc-openapi (Swagger UI)
- JUnit, Mockito e Spring Security Test
- JaCoCo
- Maven (com Maven Wrapper)

## Domínio

```text
CategoriaBebida 1 ─── N Bebida
Fornecedor      1 ─── N Bebida (opcional)
Pessoa          1 ─── 0..1 Cliente
Pessoa          1 ─── 0..1 Colaborador
Cliente         1 ─── N Venda
Colaborador     1 ─── N Venda (vendedor)
Venda           1 ─── N ItemVenda N ─── 1 Bebida
```

- Cada bebida tem código de barras único, saldo, valor unitário e estoque mínimo.
- CPF e CNPJ são validados pelos dígitos verificadores.
- Ao finalizar uma venda, o estoque de todos os itens é baixado na mesma transação. Se faltar saldo em uma bebida, nada é baixado.
- O Liquibase cria e versiona o banco; o Hibernate só valida (`ddl-auto=validate`).

## Como rodar

### Pré-requisitos

- Java 21
- Git
- Docker Desktop (para o PostgreSQL) ou um PostgreSQL local
- IntelliJ IDEA (opcional)

### 1. Configurar o `.env`

Copie o arquivo de exemplo. O `.env` fica fora do Git.

```powershell
Copy-Item .env.example .env
```

Variáveis:

| Variável | Para que serve |
|---|---|
| `DB_DEV_URL`, `DB_DEV_USERNAME`, `DB_DEV_PASSWORD` | Banco de desenvolvimento |
| `DB_TEST_URL`, `DB_TEST_USERNAME`, `DB_TEST_PASSWORD`, `DB_TEST_SCHEMA` | Banco de testes (separado do de desenvolvimento) |
| `JWT_SECRET` | Chave do JWT em Base64, com pelo menos 32 bytes |
| `INITIAL_ADMIN_ENABLED`, `INITIAL_ADMIN_*` | Criação do primeiro administrador |
| `REFRESH_TOKEN_IDLE_TIMEOUT`, `REFRESH_TOKEN_ABSOLUTE_EXPIRATION` | Prazos da sessão (padrão 30 min e 8 h) |
| `AUTH_MAX_FAILED_ATTEMPTS`, `AUTH_FAILURE_WINDOW`, `AUTH_LOCK_DURATION` | Proteção do login (padrão 5 falhas, 15 min, 15 min) |

Para gerar o `JWT_SECRET` no PowerShell:

```powershell
$jwtBytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtBytes)
[Convert]::ToBase64String($jwtBytes)
```

Primeiro administrador: preencha `INITIAL_ADMIN_NAME`, `INITIAL_ADMIN_EMAIL`, `INITIAL_ADMIN_CPF`, `INITIAL_ADMIN_LOGIN` e `INITIAL_ADMIN_PASSWORD` (de 12 caracteres a 72 bytes), use `INITIAL_ADMIN_ENABLED=true` só na primeira execução e depois volte para `false`.

Banco de testes: conectado como o usuário de testes, crie o esquema uma vez:

```sql
CREATE SCHEMA IF NOT EXISTS estoque_test AUTHORIZATION CURRENT_USER;
```

### 2. Iniciar a aplicação

No Windows:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

No macOS ou Linux:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Teste em <http://localhost:8080/api/health>. A resposta esperada é `OK`.

### 3. Rodar os testes

```powershell
.\mvnw.cmd clean verify
```

## Aulas

Cada aula termina em um estado executável, registrado por commit e tag.

| Aula | Tema |
|---|---|
| 00 | GitHub e início do projeto |
| 01 | Configuração do ambiente |
| 02 | Criação do projeto e definição do tema |
| 03 | Modelagem de domínio com Java puro |
| 04 | Persistência com JPA, PostgreSQL, profiles e Liquibase |
| 05 | Spring Data JPA, repositories, serviços e transações |
| 06 | Evolução do modelo com Fornecedor e Liquibase diff |
| 07 | API REST, DTOs, mapeadores e testes com Postman |
| 08 | Alteração, status, exclusão, movimentação de estoque e paginação |
| 09 | Documentação da API com OpenAPI e Swagger UI |
| 10 | Pessoas, clientes, colaboradores e vendas |
| 11 | Concorrência de estoque, isolamento e locking |
| 12 | Contas de acesso, BCrypt e Spring Security |
| 13 | JWT, Bearer Token e Resource Server |
| 14 | Perfis e controle de acesso |
| 15 | Estratégia de testes e cobertura JaCoCo |
| 16 | Renovação, rotação e revogação de tokens |
| 17 | Auditoria e proteção da autenticação |

O detalhamento das aulas 11 a 17 está em [docs/aulas-11-17.md](docs/aulas-11-17.md).

## Endpoints principais

Com exceção do health, do login e da renovação, as rotas exigem `Authorization: Bearer <accessToken>`.

### Autenticação e contas

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/autenticacao/login` | Login com `login` e `senha` |
| POST | `/api/autenticacao/refresh` | Troca o refresh token por um novo par |
| POST | `/api/autenticacao/logout` | Encerra a sessão atual |
| POST | `/api/autenticacao/logout-todos` | Encerra todas as sessões da conta |
| GET | `/api/contas-acesso/me` | Dados da própria conta |
| PUT | `/api/contas-acesso/me/senha` | Troca a própria senha |
| POST | `/api/contas-acesso` | Cria conta (administrador) |
| PUT | `/api/contas-acesso/{id}/perfis` | Altera perfis (administrador) |
| PUT | `/api/contas-acesso/{id}/status` | Bloqueia ou ativa (administrador) |

### Produtos e cadastros

| Rota | Operações |
|---|---|
| `/api/categorias-bebida` | Cadastro, consulta, pesquisa paginada, alteração, status (`PUT /{id}/status`) e exclusão |
| `/api/bebidas` | O mesmo, mais `POST /{id}/estoque/entradas`, `POST /{id}/estoque/saidas` e o filtro `abaixoEstoqueMinimo` |
| `/api/fornecedores` | Cadastro, consulta e listagem |
| `/api/pessoas`, `/api/clientes`, `/api/colaboradores` | Cadastro, consulta e alteração |

As pesquisas aceitam `page`, `size` e `sort` (ex.: `?page=0&size=10&sort=descricao,asc`). O tamanho padrão é 20 e o máximo, 100.

### Vendas

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/vendas` | Abre uma venda |
| GET | `/api/vendas` | Pesquisa paginada (filtro opcional `status`) |
| GET | `/api/vendas/{id}` | Consulta a venda |
| POST | `/api/vendas/{id}/itens` | Inclui item |
| DELETE | `/api/vendas/{vendaId}/itens/{itemId}` | Remove item |
| POST | `/api/vendas/{id}/finalizacao` | Finaliza e baixa o estoque |
| POST | `/api/vendas/{id}/cancelamento` | Cancela |

### Auditoria e health

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/auditoria-seguranca` | Eventos de segurança (administrador) |
| GET | `/api/health` | Verifica se a API está no ar |

## Segurança

- **Senhas** guardadas com BCrypt.
- **JWT** (HS256) com validade de 30 minutos, enviado como Bearer Token.
- **Refresh token** opaco, com rotação a cada uso. Reusar um refresh já usado revoga a sessão inteira. A sessão vence após 30 minutos sem uso ou 8 horas no total. Só o hash do token é salvo no banco.
- **Perfis**: `OPERADOR` e `ADMINISTRADOR`.

| Operação | Sem login | OPERADOR | ADMINISTRADOR |
|---|---|---|---|
| Health e documentação (dev) | Sim | Sim | Sim |
| Login, refresh e logout | Sim | Sim | Sim |
| Consultas e operações de negócio | 401 | Sim | Sim |
| Exclusões (`DELETE`) | 401 | 403 | Sim |
| Contas, perfis e auditoria | 401 | 403 | Sim |

- **Proteção contra força bruta**: após 5 falhas de login em 15 minutos, o login fica bloqueado por 15 minutos. Os valores podem ser mudados no `.env`.
- **Auditoria**: login, falhas, bloqueios, refresh, logout e mudanças de conta, senha e perfis viram eventos, sem gravar senhas ou tokens.

Mais detalhes em [docs/aulas-11-17.md](docs/aulas-11-17.md).

## Testes e cobertura

A suíte tem 97 testes passando, entre testes de domínio, serviços (Mockito), API (MockMvc), integração e concorrência.

```powershell
.\mvnw.cmd clean verify
```

- Os testes de integração precisam do PostgreSQL de testes configurado no `.env`.
- Na última execução local, a cobertura foi de 78,1% das linhas e 53,0% das decisões.
- O JaCoCo gera o relatório em `target/site/jacoco/index.html`.
- O build falha se a cobertura ficar abaixo de 70% das linhas ou 40% das decisões (branches).

## Postman e Swagger

### Postman

- [postman/estoque2026-seguranca.postman_collection.json](postman/estoque2026-seguranca.postman_collection.json): fluxo completo com login, perfil OPERADOR, renovação, logout e auditoria. Preencha `adminLogin` e `adminPassword` nas variáveis e rode as pastas em ordem.
- [postman/estoque2026.postman_collection.json](postman/estoque2026.postman_collection.json): coleção até a Aula 10 (as rotas agora pedem Bearer). Roteiro em [docs/postman-lab.md](docs/postman-lab.md).

### Swagger / OpenAPI

Com a aplicação rodando no profile `dev`:

- Swagger UI: <http://localhost:8080/swagger-ui/index.html>
- Contrato OpenAPI: <http://localhost:8080/v3/api-docs>

Faça login, copie o `accessToken` e use o botão **Authorize**. No profile `prod` o Swagger fica desligado.

## Tags do Git

Cada aula concluída tem uma tag no formato `aula-NN-nome`, por exemplo `aula-10-vendas` e `aula-17-auditoria-protecao-autenticacao`.

```bash
git tag --list
git checkout aula-10-vendas
```
