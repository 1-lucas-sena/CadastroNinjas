# CadastroDeNinjas

[![Java 21](https://img.shields.io/badge/Java-21-blue?logo=openjdk)](https://www.java.com/)
[![Spring Boot 4.1.1](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![GitHub Actions](https://github.com/1-lucas-sena/CadastroNinjas/actions/workflows/tests.yml/badge.svg)](https://github.com/1-lucas-sena/CadastroNinjas/actions/workflows/tests.yml)
![Coverage ≥90%](https://img.shields.io/badge/Coverage-%E2%89%A590%25-brightgreen)

API REST desenvolvida com **Java 21** e **Spring Boot 4.1.1** para gerenciamento de ninjas, missões, suas regras de associação e histórico permanente de missões concluídas.

## Tecnologias

- Java 21
- Spring Boot 4.1.1
- Spring Web MVC
- Spring Data JPA
- Bean Validation
- Maven e Maven Wrapper
- Flyway
- Docker, Docker Compose e Testcontainers
- Dockerfile com build em múltiplos estágios (Java 21)
- Spring Boot Actuator, para endpoints de saúde e prontidão
- PostgreSQL 17, utilizado no desenvolvimento com Docker Compose e nos testes de integração com Testcontainers
- H2 Database, disponível pelo perfil `h2` (banco local em arquivo) e em memória nos testes existentes
- JUnit 5, Spring Boot Test e MockMvc
- JaCoCo, para cobertura de testes
- GitHub Actions, para integração contínua
- SpringDoc OpenAPI e Swagger UI, para documentação interativa da API


## Funcionalidades

### Ninjas

- Cadastrar, listar, consultar por ID, atualizar e excluir ninjas.
- Validar os dados recebidos na API.
- Verificar conflitos de e-mail cadastrado.

### Missões

- Cadastrar, listar, consultar por ID, atualizar e excluir missões.
- Gerenciar rank e status das missões.
- Ativar missões inativas.

### Associação de ninjas a missões

- Atribuir uma missão a um ninja.
- Remover o vínculo entre ninja e missão.
- Transferir um ninja para outra missão.
- Inativar e concluir missões respeitando as regras de negócio.
- Reavaliar automaticamente o status das missões conforme a composição da equipe.

### Histórico de missões

- Registrar automaticamente um histórico permanente quando uma missão é concluída.
- Preservar o identificador original, o nome e o rank da missão, além da data e hora de conclusão.
- Registrar os identificadores originais, nomes e ranks dos ninjas vinculados à missão **no momento da conclusão**, inclusive os não qualificados.
- Consultar o histórico geral, um registro específico e as participações históricas de um ninja.
- Manter os registros históricos independentes de alterações ou exclusões futuras dos cadastros originais.


## Regras de negócio

### Qualificação por rank

Um ninja é considerado qualificado para uma missão quando seu rank é maior ou igual ao rank exigido pela missão.

A hierarquia dos ranks é: `D < C < B < A < S`.

### Status das missões

Os valores do enum `MissionStatus` são `AVAILABLE`, `IN_PROGRESS`, `INACTIVE` e `COMPLETED` e são utilizados nas respostas JSON e na persistência.

- Toda missão é criada com status `AVAILABLE`.
- Após a reavaliação, uma missão `AVAILABLE` ou `IN_PROGRESS` fica `IN_PROGRESS` se possuir pelo menos um ninja qualificado.
- Uma missão `IN_PROGRESS` retorna para `AVAILABLE` quando deixa de possuir ninjas qualificados.
- O status é reavaliado após atribuições, remoções, transferências e exclusões de ninjas, além de alterações nos ranks de ninjas ou missões.
- Apenas missões com status `AVAILABLE` ou `IN_PROGRESS` podem receber ninjas.

```mermaid
stateDiagram-v2
    direction LR

    [*] --> AVAILABLE : Criação

    AVAILABLE --> IN_PROGRESS : Ninja qualificado
    IN_PROGRESS --> AVAILABLE : Sem ninja qualificado

    AVAILABLE --> INACTIVE : Inativar
    IN_PROGRESS --> INACTIVE : Inativar

    INACTIVE --> AVAILABLE : Ativar

    IN_PROGRESS --> COMPLETED : Concluir
    COMPLETED --> [*]
```

O diagrama mostra as principais transições e não é exaustivo. A reavaliação não altera missões `INACTIVE` ou `COMPLETED`.

### Associação e transferência

- Um ninja pode estar vinculado a, no máximo, uma missão por vez.
- Para mudar de missão, o ninja deve remover seu vínculo atual ou realizar uma transferência.
- Uma transferência deve ter como destino uma missão diferente da atual e apta a receber ninjas.
- Não é permitido transferir o último ninja qualificado de uma missão `IN_PROGRESS` quando isso deixaria a missão sem outro ninja qualificado.

### Inativação, ativação e conclusão

- **Inativar:** permitido para missões que não estejam `COMPLETED`. A operação remove os vínculos dos ninjas com a missão.
- **Ativar:** permitido apenas para missões `INACTIVE`, alterando seu status para `AVAILABLE`.
- **Concluir:** permitido apenas para missões `IN_PROGRESS`. A operação registra o histórico da missão e dos ninjas vinculados naquele momento, altera o status para `COMPLETED` e remove os vínculos dos ninjas com a missão.
- Uma missão só pode ser excluída quando não possui ninjas vinculados.

### Preservação do histórico

- O histórico registra **somente os ninjas vinculados no instante da conclusão**; ninjas removidos ou transferidos anteriormente não entram no registro.
- A participação histórica não depende de o ninja ter rank suficiente para a missão; o rank é preservado como estava no momento da conclusão.
- O histórico armazena cópias dos dados, sem exigir que os cadastros atuais de missão ou ninja continuem existindo.
- A conclusão e o registro histórico são realizados na mesma transação: uma falha no registro impede a conclusão da missão.
- As datas de conclusão são registradas como instantes com fuso horário, em UTC.
- Os históricos são somente de leitura: não existem endpoints de criação, alteração ou exclusão direta de registros históricos.

### Unicidade de e-mail

- O e-mail dos ninjas é normalizado antes de ser salvo, removendo espaços nas extremidades e convertendo letras para minúsculas.
- Não é permitido cadastrar ou atualizar um ninja utilizando um e-mail já associado a outro ninja.
- Conflitos de e-mail retornam `409 Conflict`.
- O banco possui a restrição de unicidade `uk_ninja_email`, que impede a persistência de e-mails duplicados mesmo quando duas requisições passam pela verificação prévia da aplicação.
- Quando o `GlobalExceptionHandler` identifica uma violação da restrição `uk_ninja_email`, retorna a mensagem `"Email já cadastrado"`. Violações de integridade não identificadas por essa restrição mantêm uma mensagem genérica, sem divulgar detalhes internos.

O tratamento de conflitos é verificado em testes de exceções, requisições HTTP simultâneas e transações JDBC independentes sobre PostgreSQL. Há também testes diretos das restrições de unicidade e chave estrangeira.


## Executando o projeto

### Pré-requisitos

- JDK 21
- Git
- Docker Desktop ou Docker Engine com Docker Compose, para executar os containers e os testes com Testcontainers
- Maven Wrapper incluído no repositório (a execução integral pelo Docker não exige Maven instalado no host)

Clone o repositório:

```bash
git clone https://github.com/1-lucas-sena/CadastroNinjas.git
cd CadastroNinjas
```

Para iniciar a API com **H2 local** no Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```

No Linux ou macOS:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

Para executar a API e o PostgreSQL juntos com Docker, consulte **Execução completa com Docker Compose** abaixo. Para rodar a API pelo IntelliJ/Maven e usar o PostgreSQL em container, consulte **Executar a API localmente com PostgreSQL**.

### Banco de dados

O projeto suporta **H2** e **PostgreSQL 17**:

- **H2 local:** banco em arquivo `./data/CadastroDeNinjasDb`, acessado explicitamente pelo perfil `h2`.
- **PostgreSQL local:** banco persistente executado com Docker Compose, na porta `127.0.0.1:55432` por padrão. A API utiliza o perfil `postgres` para se conectar a ele.
- **Testes existentes:** H2 em memória pelo perfil `test`.
- **Testes de integração PostgreSQL:** containers temporários e isolados, criados pelo Testcontainers. Não usam o banco de desenvolvimento.
- **Flyway:** gerencia as migrations, com `spring.flyway.locations=classpath:db/migrations` e Hibernate configurado com `ddl-auto=validate`.

As propriedades comuns do Spring Boot, JPA e Flyway estão no `application.properties`. **As configurações de conexão e do console H2 ficam nos arquivos específicos de cada perfil**: `application-h2.properties` e `application-postgres.properties`. O arquivo `application-test.properties` mantém o H2 em memória para os testes existentes, enquanto `@ServiceConnection` conecta os testes de integração ao PostgreSQL temporário.

O `application.properties` define `spring.profiles.default=postgres`: na ausência de um perfil ativo explícito, a API seleciona PostgreSQL. É possível selecionar `h2` ou `test` explicitamente, sem alterar os demais ambientes. A senha do PostgreSQL continua obrigatória e deve ser fornecida por variável de ambiente ou pelas configurações do Docker Compose.

A estrutura inicial está em `V1__cria_tabelas_iniciais.sql`, que cria `tb_cadastro`, `tb_missoes`, a chave estrangeira, o índice de associação e a restrição `uk_ninja_email`. A migration `V2__translate_mission_status.sql` converte os valores persistidos de `DISPONIVEL`, `EM_ANDAMENTO`, `INATIVA` e `CONCLUIDA` para `AVAILABLE`, `IN_PROGRESS`, `INACTIVE` e `COMPLETED`, respectivamente. A V2 foi aplicada com sucesso no PostgreSQL local existente, sem recriar tabelas nem apagar o cadastro de ninja. A migration `V3__create_mission_history.sql` cria `tb_mission_history` e `tb_mission_history_ninja`, com a chave estrangeira entre histórico e participantes e índices para as consultas por missão e ninja. Os IDs originais de missão e ninja são armazenados como dados históricos, sem chaves estrangeiras para os cadastros atuais. A V3 também foi aplicada com sucesso no PostgreSQL local, preservando os dados existentes. A antiga sequência V1/V2/V3 de uma fase anterior do projeto havia sido consolidada em uma única V1 durante a preparação do ambiente; a V2 e a V3 atuais são migrations posteriores àquela consolidação.

**Compatibilidade de esquema:** os nomes físicos das tabelas e colunas (`tb_missoes`, `tb_cadastro`, `nome`, `idade` e `missoes_id`) são mantidos por compatibilidade. Os nomes Java e os campos JSON da API são `name`, `age` e `missionId`, conforme os DTOs.

**Atenção ao histórico Flyway:** bancos existentes que já aplicaram as migrations antigas não devem reutilizar essa V1 modificada sem uma estratégia controlada de migração ou recriação. Depois de aplicada em bancos persistentes, a V1 não deve ser editada; futuras alterações devem ser feitas em novas versões de migration.

### PostgreSQL com Docker Compose

1. Crie seu arquivo local `.env` com base no modelo versionado:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Edite o `.env` para definir `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` e, opcionalmente, `POSTGRES_PORT`. O arquivo `.env` é ignorado pelo Git; **não envie credenciais ao repositório**.
3. Inicie somente o PostgreSQL:

   ```powershell
   docker compose config --quiet
   docker compose up -d postgres
   docker compose ps
   ```

4. Confira a conexão:

   ```powershell
   docker compose exec postgres pg_isready -U ninjas -d cadastro_ninjas
   ```

O Compose publica a porta do PostgreSQL apenas em `127.0.0.1` e utiliza o volume nomeado `cadastro_ninjas_pgdata` para preservar os dados após a recriação do container. `docker compose down -v` **remove volumes e pode apagar os dados**.

As variáveis `POSTGRES_DB`, `POSTGRES_USER` e `POSTGRES_PASSWORD` inicializam um banco novo. Alterá-las no `.env` não redefine automaticamente usuários, senhas ou nomes em um volume já inicializado; nesse caso, ajuste o banco existente de forma apropriada.

O `compose.yaml` contém os serviços `postgres` e `api` habilitados por padrão. Para iniciar **somente o banco**, utilize `docker compose up -d postgres`. Para iniciar **ambos**, utilize `docker compose up -d --build`, conforme a seção seguinte. O perfil `full` do Docker Compose foi removido; o perfil `postgres` do Spring Boot permanece configurado para a API.

### Execução completa com Docker Compose

A API possui um `Dockerfile` com build em múltiplos estágios: a primeira etapa usa Maven e Java 21 para gerar o JAR; a imagem final executa a aplicação com Java 21 JRE e usuário não privilegiado. O `.dockerignore` evita incluir arquivos desnecessários no contexto de build, como `target/`, dados locais do H2 e o `.env`.

No PowerShell, após criar e configurar o `.env`, execute:

```powershell
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

O Compose inicia o PostgreSQL, aguarda o healthcheck do banco e inicia a API. O container da API utiliza a rede interna do Docker para acessar `postgres:5432`; a API fica acessível no host pela porta `8080`. Não é necessário usar `--profile full`.

Se a imagem `cadastro-ninjas-api:dev` já estiver construída, você pode iniciar os serviços sem reconstruí-la:

```powershell
docker compose up -d --no-build
```

Para consultar o funcionamento da aplicação:

```powershell
docker compose ps
docker compose logs --tail=80 api
curl.exe -i http://localhost:8080/actuator/health/readiness
curl.exe -i "http://localhost:8080/ninjas?page=0&size=10"
```

A interface Swagger UI estará disponível em `http://localhost:8080/swagger-ui.html`.

Para parar os serviços **sem apagar o volume do banco**:

```powershell
docker compose down
```

> **Cuidado:** `docker compose down -v` remove também o volume nomeado e pode apagar os dados persistidos. Se alterar o código ou as dependências da API, reconstrua a imagem com `docker compose up -d --build`.

### Healthchecks e Spring Boot Actuator

O projeto utiliza Spring Boot Actuator, expondo `health` e `info`, sem mostrar os detalhes internos de saúde publicamente. O Docker Compose acompanha a saúde dos dois serviços:

- **PostgreSQL:** executa `pg_isready` para verificar se o banco aceita conexões.
- **API:** utiliza `wget` dentro do container para consultar `http://127.0.0.1:8080/actuator/health/readiness`.

O status `Up (healthy)` no `docker compose ps` indica que o healthcheck configurado para o serviço está passando. O endpoint de prontidão da API, quando saudável, responde `HTTP 200` com `{"status":"UP"}`. O endpoint geral `/actuator/health` também está disponível.

```powershell
curl.exe -i http://localhost:8080/actuator/health
curl.exe -i http://localhost:8080/actuator/health/readiness
```

Há um teste automatizado `ActuatorHealthTest` que verifica o retorno `200 OK` e o campo `status=UP` no endpoint geral. O healthcheck do container foi validado também pela execução real do Docker Compose.

### Executar a API localmente com PostgreSQL

Para executar **somente o PostgreSQL no Docker** e iniciar a API pelo IntelliJ/Maven, execute `docker compose up -d postgres` e forneça ao processo Java as variáveis utilizadas em `application-postgres.properties`: `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` e `POSTGRES_PORT`.

No PowerShell, para o formato simples `CHAVE=valor` do `.env.example`:

```powershell
Get-Content .env | Where-Object { $_ -match '^(POSTGRES_DB|POSTGRES_USER|POSTGRES_PASSWORD|POSTGRES_PORT)=' } | ForEach-Object {
    $chave, $valor = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($chave, $valor, 'Process')
}
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres"
```

O Spring Boot executado diretamente pelo Maven ou IntelliJ **não lê automaticamente** o `.env` do Docker Compose. O arquivo `application-postgres.properties` utiliza os valores dessas variáveis, com padrões para banco, usuário e porta, mas exige a senha `POSTGRES_PASSWORD`. Na execução containerizada, as variáveis `SPRING_DATASOURCE_*` do Compose direcionam a conexão para `postgres:5432`.

Para executar com H2 local, selecione explicitamente o perfil `h2`:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```

O console web do H2 é habilitado no perfil `h2` e desabilitado no perfil `postgres`.

Arquivos de configuração:

- `src/main/resources/application.properties` — propriedades comuns, perfil padrão `postgres` e configuração do Actuator.
- `src/main/resources/application-h2.properties` — H2 local em arquivo, ativado por `h2`.
- `src/main/resources/application-postgres.properties` — conexão PostgreSQL, ativada por `postgres`.
- `src/test/resources/application-test.properties` — H2 dos testes existentes.
- `compose.yaml`, `.env.example` e `.gitignore` — containers e variáveis locais.


## Documentação interativa da API

O projeto utiliza **SpringDoc OpenAPI** para gerar automaticamente a documentação da API, disponibilizando uma interface interativa por meio do **Swagger UI**.

Após iniciar a aplicação, a documentação pode ser acessada nos seguintes endereços:

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **Especificação OpenAPI (JSON):** http://localhost:8080/v3/api-docs

### Recursos disponíveis

O Swagger UI permite:

- Visualizar os endpoints e seus métodos HTTP.
- Consultar os parâmetros, DTOs e modelos de resposta.
- Identificar os códigos de resposta HTTP documentados.
- Executar requisições diretamente pelo navegador.
- Consultar os parâmetros de paginação e ordenação.

### Organização dos endpoints

A documentação está organizada em quatro grupos:

| Grupo | Quantidade de endpoints |
| --- | ---: |
| Ninjas | 5 |
| Missões | 6 |
| Associação de Ninjas e Missões | 5 |
| Histórico de Missões | 3 |
| **Total** | **19** |

A documentação OpenAPI apresenta o título **CadastroDeNinjas API**, versão `1.0.0`.

> **Observação:** as requisições executadas pelo Swagger UI utilizam a API real e podem modificar os dados do banco local. Operações de cadastro, atualização e exclusão devem ser executadas com atenção.

## Principais rotas

| Método | Rota | Descrição |
| --- | --- | --- |
| `GET` | `/ninjas` | Listar ninjas |
| `GET` | `/ninjas/{id}` | Consultar ninja por ID |
| `POST` | `/ninjas` | Cadastrar ninja |
| `PUT` | `/ninjas/{id}` | Atualizar ninja |
| `DELETE` | `/ninjas/{id}` | Excluir ninja |
| `GET` | `/missions` | Listar missões |
| `GET` | `/missions/{id}` | Consultar missão por ID |
| `POST` | `/missions` | Cadastrar missão |
| `PUT` | `/missions/{id}` | Atualizar missão |
| `DELETE` | `/missions/{id}` | Excluir missão |
| `PATCH` | `/missions/{id}/activate` | Ativar missão |
| `PATCH` | `/ninjas/{ninjaId}/missions/{missionId}` | Atribuir missão a um ninja |
| `DELETE` | `/ninjas/{ninjaId}/mission` | Remover missão de um ninja |
| `PATCH` | `/ninjas/{ninjaId}/transfers/{newMissionId}` | Transferir ninja para outra missão |
| `PATCH` | `/missions/{id}/deactivate` | Inativar missão |
| `PATCH` | `/missions/{id}/complete` | Concluir missão |
| `GET` | `/mission-history` | Listar missões concluídas e seus participantes |
| `GET` | `/mission-history/{id}` | Consultar um registro histórico pelo ID do histórico |
| `GET` | `/ninjas/{id}/mission-history` | Consultar participações históricas pelo ID original do ninja |


## Paginação e ordenação

Os endpoints de listagem de ninjas e missões oferecem suporte à paginação e ordenação utilizando o Spring Data JPA. **Os endpoints de histórico retornam listas JSON, sem paginação nesta versão**, ordenadas da conclusão mais recente para a mais antiga.

### Endpoints

- `GET /ninjas`
- `GET /missions`

### Parâmetros disponíveis

| Parâmetro | Descrição | Valor padrão |
| --- | --- | --- |
| `page` | Número da página, começando em zero | `0` |
| `size` | Quantidade de registros por página, limitada a 50 | `10` |
| `sort` | Campo e direção da ordenação | `id,asc` |

### Exemplos de requisições

Listar os dez primeiros ninjas, ordenados pelo ID:

```http
GET /ninjas?page=0&size=10
```

Listar a segunda página de ninjas, com três registros por página, em ordem alfabética:

```http
GET /ninjas?page=1&size=3&sort=name,asc
```

Listar a primeira página de missões, ordenadas pelo nome:

```http
GET /missions?page=0&size=5&sort=name,asc
```

### Limite e validação da ordenação

O tamanho padrão é de **10 registros por página**, com limite máximo de **50**. Se `size` for maior que 50, a API aplica automaticamente `size=50` e retorna `200 OK`.

Os endpoints aceitam ordenação por propriedades Java válidas das entidades (por exemplo, `name`, não pela coluna SQL `nome`). Uma propriedade inexistente, como em `GET /ninjas?sort=campoInexistente,asc`, retorna `400 Bad Request`, com uma mensagem como:

```json
{
  "timestamp": "2026-12-04T21:26:57",
  "status": 400,
  "error": "Bad Request",
  "message": "Campo de ordenação inválido: campoInexistente"
}
```

O horário acima é ilustrativo. A verificação de campo inexistente não significa que todos os valores inválidos possíveis para `page`, `size` e `sort` tenham exatamente a mesma resposta.

### Estrutura da resposta

As listagens de ninjas e missões utilizam o `PagedModel` do Spring Data, configurado por meio de `PageSerializationMode.VIA_DTO`, para disponibilizar uma estrutura JSON estável.

A resposta contém o campo `content`, com os registros da página solicitada, e o objeto `page`, que reúne os metadados da paginação.

Exemplo ilustrativo de uma resposta de `GET /ninjas?page=0&size=2&sort=name,asc`:

```json
{
  "content": [
    {
      "id": 1,
      "name": "Naruto",
      "email": "naruto@konoha.com",
      "age": 17,
      "rank": "A",
      "missionId": null
    },
    {
      "id": 2,
      "name": "Sasuke",
      "email": "sasuke@konoha.com",
      "age": 18,
      "rank": "S",
      "missionId": null
    }
  ],
  "page": {
    "size": 2,
    "number": 0,
    "totalElements": 2,
    "totalPages": 1
  }
}
```

### Metadados da paginação

| Campo | Descrição |
| --- | --- |
| `content` | Registros da página solicitada |
| `page.size` | Quantidade máxima de registros por página |
| `page.number` | Número da página atual, começando em zero |
| `page.totalElements` | Quantidade total de registros disponíveis |
| `page.totalPages` | Quantidade total de páginas |

A configuração é aplicada globalmente por meio da classe `PaginationConfig`, sem necessidade de modificar os controllers ou services.

**Observação:** a representação paginada utiliza `content` e `page`. Os parâmetros `page`, `size` e `sort` continuam disponíveis nas requisições, mas a resposta não contém mais os campos `first`, `last`, `empty`, `numberOfElements`, `pageable` e `sort` da representação antiga.


## Códigos de resposta HTTP

A API utiliza os seguintes códigos de resposta:

| Código | Significado | Quando ocorre |
| --- | --- | --- |
| `200 OK` | Requisição bem-sucedida | Consultas, atualizações e operações com retorno |
| `201 Created` | Recurso criado | Cadastro de ninjas e missões |
| `204 No Content` | Operação concluída sem corpo | Exclusão de ninjas e missões |
| `400 Bad Request` | Requisição inválida | Falhas de validação, JSON inválido ou parâmetros incorretos |
| `404 Not Found` | Recurso não encontrado | Ninja, missão ou registro histórico inexistente |
| `409 Conflict` | Conflito | Violação das regras de negócio ou integridade dos dados |

Os erros da API são tratados de forma centralizada pelo `GlobalExceptionHandler`, responsável por padronizar as respostas para falhas de validação, recursos não encontrados, conflitos de regras de negócio, violações de integridade dos dados e problemas na leitura do JSON.

As respostas tratadas pelo `GlobalExceptionHandler` incluem informações como código HTTP, mensagem descritiva e data e hora da ocorrência. Os erros de validação também apresentam os campos inválidos e suas respectivas mensagens. Algumas respostas HTTP geradas diretamente pelo framework podem ter formato diferente.

Quando um mesmo campo viola mais de uma regra de validação, suas mensagens são agrupadas em uma única string, separadas por `; `. Se alguma violação não possuir mensagem, o texto padrão será `"Valor inválido"`. O formato `errors` continua sendo um objeto cujas chaves são os nomes dos campos.


## Exemplos de utilização da API

Os exemplos abaixo consideram a aplicação executando localmente em `http://localhost:8080`. Os IDs apresentados são ilustrativos.

### Cadastrar um ninja

**Requisição**

```http
POST /ninjas
Content-Type: application/json
```

```json
{
  "name": "Naruto Uzumaki",
  "email": "naruto@konoha.com",
  "age": 17,
  "rank": "A"
}
```

**Resposta de sucesso, HTTP 201 Created**

```json
{
  "id": 1,
  "name": "Naruto Uzumaki",
  "email": "naruto@konoha.com",
  "age": 17,
  "rank": "A",
  "missionId": null
}
```

O campo `missionId` representa a missão associada ao ninja. Quando não existe associação, o valor é `null`.

O e-mail é normalizado antes de ser armazenado, utilizando letras minúsculas e removendo espaços nas extremidades.

### Cadastrar uma missão

**Requisição**

```http
POST /missions
Content-Type: application/json
```

```json
{
  "name": "Proteger a Vila da Folha",
  "rank": "B"
}
```

**Resposta de sucesso, HTTP 201 Created**

```json
{
  "id": 1,
  "name": "Proteger a Vila da Folha",
  "rank": "B",
  "status": "AVAILABLE"
}
```

Toda missão é criada com status `AVAILABLE`.

### Atribuir uma missão a um ninja

**Requisição**

```http
PATCH /ninjas/1/missions/1
```

**Resposta de sucesso, HTTP 200 OK**

```json
{
  "id": 1,
  "name": "Naruto Uzumaki",
  "email": "naruto@konoha.com",
  "age": 17,
  "rank": "A",
  "missionId": 1
}
```

Como o ninja possui rank `A` e a missão exige rank `B`, ele é considerado qualificado. A missão passa automaticamente para `IN_PROGRESS`.


### Concluir uma missão e consultar o histórico

Depois de atribuir pelo menos um ninja qualificado à missão e confirmar o status `IN_PROGRESS`, conclua-a:

```http
PATCH /missions/1/complete
```

**Resposta ilustrativa, HTTP 200 OK**

```json
{
  "id": 1,
  "name": "Proteção da Vila da Folha",
  "rank": "D",
  "status": "COMPLETED"
}
```

A conclusão registra o histórico **antes de desvincular os ninjas**. O cadastro do ninja permanece ativo e seu campo `missionId` passa a `null`.

Para consultar o histórico geral, um registro específico ou as participações de um ninja:

```http
GET /mission-history
GET /mission-history/1
GET /ninjas/1/mission-history
```

**Exemplo ilustrativo de registro histórico:**

```json
{
  "id": 1,
  "missionId": 1,
  "missionName": "Proteção da Vila da Folha",
  "missionRank": "D",
  "completedAt": "2026-12-13T03:01:01Z",
  "participants": [
    {
      "ninjaId": 1,
      "ninjaName": "Naruto Uzumaki",
      "ninjaRank": "A"
    }
  ]
}
```

`GET /mission-history` e `GET /ninjas/{id}/mission-history` retornam **listas** de objetos nesse formato; `GET /mission-history/{id}` retorna **um único objeto**. Um histórico por ID inexistente retorna `404 Not Found`, enquanto uma listagem sem resultados retorna `200 OK` com `[]`. Os IDs e a data do exemplo são ilustrativos; `completedAt` é exposto em UTC (`Z`). O histórico permanece consultável mesmo se o cadastro original do ninja for excluído posteriormente.

### Exemplo de erro de validação

Ao tentar cadastrar um ninja com nome de apenas dois caracteres, idade negativa e e-mail inválido, a API responde com `400 Bad Request`.

**Requisição**

```http
POST /ninjas
Content-Type: application/json
```

```json
{
  "name": "ab",
  "email": "email-invalido",
  "age": -5,
  "rank": "A"
}
```

**Resposta de erro, HTTP 400 Bad Request**

```json
{
  "timestamp": "2026-10-29T20:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Erro de validação",
  "errors": {
    "name": "Nome deve ter entre 3 e 100 caracteres",
    "email": "Email deve ser válido",
    "age": "Idade deve ser maior que zero"
  }
}
```

A resposta identifica os campos inválidos por meio do objeto `errors`, apresentando as respectivas mensagens de validação. Se houver mais de uma mensagem para o mesmo campo, elas serão concatenadas com `; `.

### Exemplo de conflito de e-mail

Quando uma tentativa de cadastro utiliza um e-mail já associado a outro ninja, a API retorna `409 Conflict`.

**Requisição**

```http
POST /ninjas
Content-Type: application/json
```

```json
{
  "name": "Outro Ninja",
  "email": "naruto@konoha.com",
  "age": 20,
  "rank": "C"
}
```

**Resposta de erro, HTTP 409 Conflict**

```json
{
  "timestamp": "2026-10-29T20:31:00",
  "status": 409,
  "error": "Conflict",
  "message": "Email já cadastrado"
}
```

A API impede o cadastro de ninjas com e-mails duplicados, considerando a normalização para letras minúsculas e a remoção de espaços nas extremidades.

> **Observação:** os valores de `timestamp` e os IDs apresentados são ilustrativos. As mensagens de erro seguem as definições do `GlobalExceptionHandler`, das validações dos DTOs e do `NinjaService`.

## Testes automatizados

O projeto conta com **198 testes automatizados aprovados** na última execução de `clean verify`. A suíte inclui testes unitários, testes com H2 e testes de integração com PostgreSQL via Testcontainers. Eles abrangem serviços, controllers, regras de negócio, validações, persistência, migrations, concorrência, integridade referencial, monitoramento de saúde e o registro e consulta do histórico de missões. Entre os cenários do histórico estão o registro dos participantes, a preservação dos dados originais, a conclusão inválida, a falha no serviço de histórico e as respostas dos três endpoints GET.

A suíte utiliza **JUnit 5, Spring Boot Test, MockMvc, H2 em memória e Testcontainers com PostgreSQL 17**. Para executar os testes PostgreSQL, o Docker Engine deve estar disponível. Os containers de teste são independentes do volume do banco de desenvolvimento.

Para executar os testes e gerar o relatório de cobertura no Windows:

```powershell
.\mvnw.cmd clean verify
```

No Linux ou macOS:

```bash
./mvnw clean verify
```

O relatório HTML do JaCoCo é gerado em:

```text
target/site/jacoco/index.html
```

### Resultados de cobertura

Um relatório de cobertura histórico, anterior à implementação do histórico de missões, apresentou os percentuais abaixo:

| Indicador | Cobertura |
| --- | ---: |
| Instruções | 99,6% |
| Ramificações | 100% |
| Linhas | 99,4% |
| Métodos | 98,7% |

Esses percentuais são históricos e podem variar conforme novas funcionalidades forem implementadas. A execução mais recente com 198 testes confirmou que o limite mínimo de cobertura foi atendido; consulte `target/site/jacoco/index.html` para obter os percentuais atualizados.

A cobertura de 100% das ramificações indica que todos os caminhos condicionais contabilizados pelo JaCoCo foram executados pelos testes, mas não significa ausência completa de defeitos.

### Cobertura mínima exigida

O projeto utiliza o `jacoco:check` para exigir uma cobertura mínima de **90% das ramificações**.

Essa verificação é executada durante a fase `verify` do Maven. Caso a cobertura fique abaixo do limite estabelecido, a compilação é reprovada com `BUILD FAILURE`.

Como o GitHub Actions executa `mvn -B clean verify`, essa regra também é aplicada no CI. Os testes com Testcontainers exigem um runner com Docker disponível; essa condição deve ser confirmada na execução do workflow antes do merge.


## Integração contínua

O workflow em `.github/workflows/tests.yml` utiliza o GitHub Actions para:

1. Preparar um ambiente com Java 21.
2. Executar `mvn -B clean verify`.
3. Gerar o relatório de cobertura JaCoCo.
4. Publicar o relatório como artifact da execução.

### Execução automática

O workflow executa automaticamente em:

- **Pushes na `main`:** executa os testes após alterações integradas à branch principal.
- **Pull Requests direcionados à `main`:** executa os testes antes da integração do código, inclusive quando o PR recebe novos commits.

Essa configuração evita execuções redundantes em branches de desenvolvimento sem PR aberto.

### Proteção da branch principal

A branch `main` possui uma regra de proteção que exige a aprovação do check `Testes Java 21` antes do merge.

Essa configuração permite validar continuamente as alterações e reduz o risco de incorporar código que não passou pelos testes automatizados.

## Fluxo de contribuição

O desenvolvimento de novas funcionalidades e correções deve seguir o fluxo:

1. Criar uma branch específica a partir da `main`.
2. Implementar a funcionalidade ou correção.
3. Adicionar ou atualizar os testes automatizados correspondentes.
4. Executar os testes localmente com `mvn clean verify`.
5. Realizar commit e push da branch.
6. Abrir uma Pull Request direcionada à `main`.
7. Verificar a aprovação dos checks obrigatórios do GitHub Actions.
8. Realizar o merge após a validação.


## Estrutura do projeto

```text
CadastroNinjas/
├── .github/
│   └── workflows/
│       └── tests.yml
├── Dockerfile
├── .dockerignore
├── compose.yaml
├── .env.example
├── .gitignore
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── lucassena/ninjamanagement/
│   │   │       ├── actuator/
│   │   │       ├── config/
│   │   │       ├── exception/
│   │   │       ├── integration/
│   │   │       ├── mission/
│   │   │       ├── missionstatus/
│   │   │       ├── missionhistory/
│   │   │       ├── ninja/
│   │   │       ├── ninjamission/
│   │   │       ├── util/
│   │   │       └── NinjaManagementApplication.java
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── application-h2.properties
│   │       ├── application-postgres.properties
│   │       └── db/migrations/
│   │           ├── V1__cria_tabelas_iniciais.sql
│   │           ├── V2__translate_mission_status.sql
│   │           └── V3__create_mission_history.sql
│   └── test/
│       ├── java/ (inclui integration/PostgresIntegrationTest.java, actuator/ActuatorHealthTest.java
│       │          e testes de missionhistory/)
│       └── resources/
│           └── application-test.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```