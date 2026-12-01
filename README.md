# API de Solicitações de Atendimento

API REST (backend only) para um sistema de solicitações de atendimento: o **cliente** cria a solicitação
em um wizard de 3 etapas com rascunho, o **analista** avalia somente as solicitações das UFs que cobre,
e o **admin** gerencia usuários internos, avalia em qualquer UF e consulta todas as solicitações. Inclui busca no Elasticsearch, auditoria via AOP e métricas.

**Stack:** Java 21 · Spring Boot 3.5 · PostgreSQL 16 + Flyway · Elasticsearch 8 · Spring Security
(JWT HS256, resource server nativo) · Bean Validation · Spring AOP · Micrometer/Prometheus ·
springdoc-openapi · JUnit 5, Mockito, AssertJ e Testcontainers.

---

## Como rodar

Pré-requisito: Docker.

```bash
docker compose up --build
```

Sobe `postgres`, `elasticsearch` e `app` (a app espera os dois ficarem saudáveis). Em seguida:

| O quê | Onde |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Jornada completa pronta para executar | [`requests.http`](requests.http) (extensão REST Client do VS Code) |
| Health | http://localhost:8080/actuator/health |

**Admin inicial** (valores de desenvolvimento, definidos no `docker-compose.yml`):
`admin@desafio.com` / `Admin@12345`. Ele é criado no startup a partir de `BOOTSTRAP_ADMIN_*`, só se
ainda não existir nenhum ADMIN. Não há senha em migration nem no código.

### Rodando a app fora do Docker

```bash
docker compose up -d postgres elasticsearch
export JWT_SECRET=dev-only-secret-troque-em-producao-0123456789abcdef
export BOOTSTRAP_ADMIN_EMAIL=admin@desafio.com BOOTSTRAP_ADMIN_PASSWORD=Admin@12345
./mvnw spring-boot:run
```

### Testes

```bash
./mvnw verify      # 63 unitários (surefire) + integração com Testcontainers (failsafe); requer Docker
./mvnw test        # só os unitários, sem Docker
```

### Variáveis de ambiente

| Variável | Padrão | Observação |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `localhost:5432/solicitacoes`, `app`/`app` | |
| `ES_URIS` | `http://localhost:9200` | |
| `JWT_SECRET` | — (obrigatória) | mínimo de 32 caracteres; a app não sobe sem ela |
| `JWT_EXPIRATION` | `PT1H` | |
| `BOOTSTRAP_ADMIN_EMAIL` / `_PASSWORD` | vazias | se vazias, nenhum admin é criado |
| `VIACEP_URL` | `https://viacep.com.br/ws` | timeouts de 2s (conexão) e 3s (leitura) |

---

## Endpoints

| Método e rota | Quem | O que faz |
|---|---|---|
| `POST /auth/register` | público | auto-cadastro; **sempre** cria CLIENT (o `role` enviado é ignorado) |
| `POST /auth/login` | público | retorna o JWT |
| `POST /admin/users` | ADMIN | cria ANALYST (exige ≥ 1 UF) ou ADMIN |
| `PUT /admin/users/{id}/coverage` | ADMIN | redefine as UFs de um analista; vale na hora |
| `GET /admin/users`, `GET /admin/users/{id}` | ADMIN | lista paginada (filtro por role) e detalhe |
| `GET /admin/solicitations`, `GET /admin/solicitations/{id}` | ADMIN | leitura de qualquer solicitação, inclusive rascunhos (filtros `status`, `clientId`, `state`) |
| `POST /solicitations` | CLIENT | cria rascunho (DRAFT, `currentStep` 1) |
| `PUT /solicitations/{id}/steps/basic-data` | CLIENT dono | etapa 1 |
| `PUT /solicitations/{id}/steps/address` | CLIENT dono | etapa 2 (consulta o ViaCEP) |
| `PUT /solicitations/{id}/steps/confirmation` | CLIENT dono | etapa 3 |
| `POST /solicitations/{id}/submit` | CLIENT dono | validação completa, DRAFT → SUBMITTED |
| `GET /solicitations`, `GET /solicitations/{id}` | CLIENT dono | listar e retomar de onde parou |
| `GET /analyst/solicitations/{id}` | ANALYST (UF no coverage), ADMIN | detalhe |
| `POST /analyst/solicitations/{id}/start` | ANALYST (UF no coverage), ADMIN | SUBMITTED → IN_REVIEW |
| `POST /analyst/solicitations/{id}/decide` | ANALYST (UF no coverage), ADMIN | IN_REVIEW → APPROVED/REJECTED, comentário de 10 a 1000 caracteres |
| `GET /analyst/solicitations/search` | ANALYST, ADMIN | busca no Elasticsearch; resposta `{items, page, size, total, totalPages}` |
| `POST /admin/search/reindex` | ADMIN | regrava o índice a partir do PostgreSQL |
| `GET /admin/audit-logs` | ADMIN | trilha de auditoria com filtros |
| `GET /actuator/prometheus` | ADMIN | métricas |

Parâmetros da busca: `q`, `status`, `serviceType`, `priority`, `state` (uma ou várias UFs),
`dateFrom`/`dateTo` (data de criação, dias inclusivos, fuso de São Paulo), `page`, `size` (1–100) e
`sort` (`createdAt`, `updatedAt`, `submittedAt`, `preferredDate`, `estimatedValue`, `priority`, `title` ou
`relevance`, com `,asc` ou `,desc`).

---

## Arquitetura

Pacotes **por funcionalidade** e, dentro deles, por camada:

```
auth/          cadastro e login
user/          usuários, roles e coverage de UFs          api · application · domain
solicitation/  wizard, máquina de estados, analista       api · application · domain · infra
cep/           porta CepLookup + adaptador ViaCEP          (DIP: o domínio não conhece o ViaCEP)
search/        documento, indexação e busca no Elasticsearch
audit/         @Audit, aspect e audit_logs
common/        segurança, erros, validação, configuração
```

- **`api`**: controllers e DTOs (records). Nenhuma entidade JPA é exposta.
- **`application`**: services que orquestram os casos de uso e as políticas de acesso.
- **`domain`**: entidades com comportamento. A `Solicitation` guarda a máquina de estados (`submit()`,
  `startReview()`, `decide()`) e lança erro em transições inválidas. Os services não alteram status
  diretamente.
- **Dependências num só sentido:** `search` e as métricas dependem de `solicitation` por **eventos**.
  O domínio só publica `SolicitationChangedEvent` e não sabe que existe Elasticsearch.

```
Controller ─▶ Service ─▶ Entidade (regras de estado) ─▶ PostgreSQL (fonte da verdade)
                 │
                 └─ publica evento ──(AFTER_COMMIT)──▶ Indexer ─▶ Elasticsearch
                                                 └──▶ Métricas
@Audit (aspect, por fora da transação) ─▶ audit_logs (REQUIRES_NEW)
```

---

## Decisões de design

### Wizard e validação
- **Cada etapa é validada inteira ao ser salva** e persistida isoladamente. O `currentStep` avança e
  **não volta** se o cliente reeditar uma etapa anterior. `currentStep = 4` significa "pronta para submit".
- **Wizard sequencial:** não é possível salvar a etapa N+1 antes da N (422 `STEP_NOT_AVAILABLE`).
- **Regras escritas uma vez só:** ficam nas anotações dos DTOs (`@Size`, `@FutureOrPresent`,
  `@HighPriorityMinimumValue`...). No submit, os 3 DTOs são **reconstruídos a partir do estado salvo**
  e validados de novo. Assim o submit também pega regras dependentes do tempo: uma `preferredDate`
  válida no dia em que foi salva pode ter virado passado.
- **Trim antes da validação** (no construtor dos records): `"  ab  "` conta como 2 caracteres.
- **`Clock` injetável**, também usado pelo Bean Validation: "data no passado" é testável e usa o fuso de
  São Paulo.

### ViaCEP
- Atrás da porta `CepLookup`, com **timeouts curtos**. CEP inexistente → 422; serviço fora do ar →
  **503 em ~2s**. Nos dois casos **a etapa não é concluída**, porque a consulta acontece antes de alterar
  o agregado.
- **CEP geral de cidade** (o ViaCEP não traz rua nem bairro): o cliente pode informá-los. O valor do
  ViaCEP sempre prevalece quando existe.

### Erros
Todo erro segue a **RFC 7807** (`application/problem+json`), no mesmo formato, incluindo 401 e 403 da
cadeia de filtros do Spring Security:

```json
{
  "status": 422, "code": "SOLICITATION_INCOMPLETE",
  "detail": "A solicitação não pode ser submetida: há pendências na(s) etapa(s) 2, 3.",
  "incompleteSteps": [2, 3],
  "errors": [
    { "step": 2, "field": "cep", "message": "é obrigatório" },
    { "step": 3, "field": "estimatedValue", "message": "deve ser maior ou igual a 100 quando a prioridade é HIGH" }
  ]
}
```

`code` é estável, para tratamento programático. Semântica: 400 formato · 401 sem token ·
403 sem permissão · 404 não existe ou não é seu · 409 estado incompatível ou modificação concorrente ·
422 regra de negócio · 503 dependência fora.

### Segurança: role, dono e UF
1. **Role**, na borda (`SecurityConfig`, por prefixo de rota). O padrão é `denyAll`.
2. **Dono**: a consulta já filtra pelo cliente (`findByIdAndClientId`). Solicitação de outro cliente
   retorna **404**, para não revelar que o id existe.
3. **Coverage de UF**: centralizado na `ReviewerAccessPolicy`, usada pelo detalhe, start, decide **e** busca.
   - UF fora do coverage → **403** com mensagem explícita (usuário interno; a clareza ajuda o suporte).
   - **Na busca, a UF é forçada:** o filtro efetivo é `coverage ∩ state pedido`. Pedir só UFs fora do
     coverage retorna lista vazia, nunca "sem filtro".
   - **O coverage não vai no JWT:** é lido do banco a cada operação, então remover uma UF ou desativar
     um usuário vale na hora, sem esperar o token expirar.
   - Rascunhos não entram no fluxo de avaliação: não aparecem para o analista nem na busca. Na busca, a exclusão
     é uma allow-list de status (`SUBMITTED`, `IN_REVIEW`, `APPROVED`, `REJECTED`), e não um "exceto
     DRAFT": se o mapping do índice estiver errado, a busca falha fechada em vez de expor rascunhos.
   - As rotas `/solicitations/**` são exclusivas do CLIENT dono. O ADMIN atua como avaliador (todas as
     UFs), na gestão de usuários e tem **leitura** de todas as solicitações, inclusive rascunhos, em
     `/admin/solicitations`. Ele não altera o rascunho em nome do cliente: as escritas seguem pelos fluxos do
     cliente e do analista, onde estão as regras.

Outros cuidados: BCrypt; senha de 8 a 72 caracteres (o BCrypt ignora o que passa de 72 bytes); login
com **tempo constante**, que não revela se o e-mail existe; JWT validado por assinatura, expiração e
issuer; segredo com tamanho mínimo validado no startup; lock otimista (`@Version`) contra decisões
concorrentes.

### Elasticsearch
- **Modelo de leitura separado** (`SolicitationDocument`), desnormalizado.
- **Indexação após o commit** (`@TransactionalEventListener(AFTER_COMMIT)`) ao criar, salvar etapa,
  submeter, iniciar análise e decidir. Um rollback nunca chega ao índice. Se o ES falhar, a escrita do
  usuário não falha: o erro é logado, vira métrica (`search_index_failures_total`) e
  `POST /admin/search/reindex` recompõe o índice a partir do PostgreSQL.
- **Versão externa:** cada documento é gravado com a versão JPA (`@Version`) e `version_type=external_gte`.
  Uma escrita mais antiga (de outra transação, ou do reindex concorrente) nunca sobrescreve uma mais nova.
- **Reindex sem apagar o índice:** regrava todos os documentos, sem janela vazia. O índice só é criado
  pela aplicação, com o mapping dela; no compose, `action.auto_create_index` impede a criação implícita.
- **Analyzer em português** (stemmer + `asciifolding`): `instalacao` encontra "Instalação".
  `multi_match` com `fuzziness: AUTO` (tolera erro de digitação) e pesos `title^3`, `city^2`.
- **Texto em `must`** (influencia a relevância) e **demais critérios em `filter`** (sem score e
  cacheáveis pelo ES).
- **Ordenação por lista fechada de campos.** `priority` usa um rank numérico (a ordem alfabética daria
  HIGH < LOW < MEDIUM). Há desempate estável para a paginação, e o tamanho da página fica dentro do
  `max_result_window`.

### Auditoria (AOP)
- `@Audit(action, resourceId = "#id", details = "#decision")` em **ações críticas apenas**: cadastro,
  login, criação de usuário, coverage, criar, submeter, iniciar análise e decidir solicitação, e reindex.
  Salvar etapa de rascunho não é auditado (seria ruído).
- O aspect roda **por fora da transação**: SUCCESS só é gravado depois do commit, e uma falha no
  commit (ex.: lock otimista) aparece como FAILURE `CONCURRENT_MODIFICATION`.
- A gravação usa **`REQUIRES_NEW`**: tentativas negadas (403, 409, 422, login inválido) ficam
  registradas mesmo com rollback.
- As expressões SpEL são avaliadas em `SimpleEvaluationContext` (privilégio mínimo). Senhas nunca
  são registradas.

### Métricas (Micrometer)
`solicitations_drafts/submitted/review_started/decided_total` (com tags tipo, prioridade, UF e decisão),
`solicitations_decision_lead_time_seconds` (do submit à decisão, p50/p95), `search_queries_seconds`,
`search_index_failures_total` e `cep_lookups_seconds{outcome}`, além das métricas HTTP do actuator.
Os contadores de negócio vêm de eventos AFTER_COMMIT, então só contam o que foi commitado. As tags
usam apenas enums, nunca ids, para não explodir o número de séries no Prometheus.

### Testes
- **Unitários (63)**, sem Spring e com relógio fixo: máquina de estados, regras de cada etapa,
  política de acesso e UF forçada, ordenação da busca, orquestração com o ViaCEP e o aspect de
  auditoria (via `AspectJProxyFactory`).
- **Integração** (`SolicitationJourneyIT`): PostgreSQL e Elasticsearch **reais** via Testcontainers,
  com o ViaCEP substituído por um stub. Percorre a jornada HTTP completa: cadastro → etapas → submit →
  start → decide → busca com UF forçada → reindex → auditoria, conferindo 403, 404, 409 e 422,
  que rascunhos não aparecem na busca e que o reindex preserva o mapping.

---

## Trade-offs e limitações conhecidas

- **Busca quase em tempo real:** o ES torna uma alteração visível em ~1s. Para "ler o que acabou de
  escrever", o caminho é o `GET` por id, que vem do PostgreSQL.
- **Mudança de mapping exige um índice novo.** O reindex atual regrava documentos, mas não migra o
  mapping. Em produção: índice versionado atrás de um alias, com troca atômica.
- **Indexação síncrona após o commit:** é simples e dá consistência rápida, mas acrescenta a latência
  do ES à requisição. Com volume alto: outbox + consumidor assíncrono.
- **`dateFrom`/`dateTo` filtram pela data de criação.** O enunciado não especifica qual data.
- **Qualquer analista que cubra a UF pode decidir**, não só quem iniciou a análise. O enunciado não
  pede essa restrição. Quem decide fica registrado.
- **Falha ao gravar a auditoria não derruba a operação** (disponibilidade acima de completude). Em
  contexto regulado, eu inverteria essa escolha.
- **`/actuator/prometheus` exige JWT de ADMIN.** Em produção, eu exporia o actuator numa porta
  interna (`management.server.port`) para o scraper.
- **Fora do escopo, por orientação do enunciado:** refresh token, recuperação de senha, anexos,
  notificações e pagamentos.
