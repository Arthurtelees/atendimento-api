# atendimento-api

API REST para solicitações de atendimento. O cliente cria a solicitação em um wizard de 3 etapas, com
rascunho salvo a cada etapa. O analista avalia apenas as solicitações das UFs que cobre. O admin gerencia
os usuários internos, avalia em qualquer UF e consulta todas as solicitações.

Java 21, Spring Boot 3.5, PostgreSQL 16 com Flyway, Elasticsearch 8, Spring Security com JWT, Bean
Validation, Spring AOP, Micrometer e springdoc-openapi. Testes com JUnit 5, Mockito e Testcontainers.

## Como rodar

Requer apenas Docker. Rodar os testes ou a aplicação fora do Docker requer também o JDK 21.

```bash
docker compose up --build
```

O compose sobe o PostgreSQL, o Elasticsearch e a aplicação, que só inicia depois que os dois estão
saudáveis. Na primeira execução o build baixa as dependências do Maven e leva alguns minutos. Apenas a
porta da aplicação é exposta; se a 8080 estiver ocupada, use `APP_PORT=8081 docker compose up --build`.

- Swagger: http://localhost:8080/swagger-ui.html
- Jornada completa, pronta para executar: [`requests.http`](requests.http) (extensão REST Client do VS Code)
- Health: http://localhost:8080/actuator/health

O admin inicial é `admin@atendimento.com` / `Admin@12345`, criado no startup a partir das variáveis
`BOOTSTRAP_ADMIN_*` caso ainda não exista nenhum admin. Esses valores são de desenvolvimento e ficam só
no `docker-compose.yml`.

Para rodar a aplicação fora do Docker:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d postgres elasticsearch
export JWT_SECRET=dev-only-secret-troque-em-producao-0123456789abcdef
export BOOTSTRAP_ADMIN_EMAIL=admin@atendimento.com BOOTSTRAP_ADMIN_PASSWORD=Admin@12345
./mvnw spring-boot:run
```

### Testes

```bash
./mvnw test     # unitários, sem Docker
./mvnw verify   # unitários + integração com PostgreSQL e Elasticsearch reais (Testcontainers)
```

### Variáveis de ambiente

| Variável | Padrão | |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | `localhost:5432/atendimento`, `app`, `app` | |
| `ES_URIS` | `http://localhost:9200` | |
| `JWT_SECRET` | | obrigatória, mínimo de 32 caracteres |
| `JWT_EXPIRATION` | `PT1H` | |
| `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` | | sem elas nenhum admin é criado |
| `VIACEP_URL` | `https://viacep.com.br/ws` | timeout de 2s na conexão e 3s na leitura |

## Endpoints

| Rota | Perfil | Descrição |
|---|---|---|
| `POST /auth/register` | público | cadastro; sempre cria CLIENT |
| `POST /auth/login` | público | retorna o JWT |
| `POST /admin/users` | ADMIN | cria ANALYST (com ao menos uma UF) ou ADMIN |
| `PUT /admin/users/{id}/coverage` | ADMIN | redefine as UFs de um analista |
| `PUT /admin/users/{id}/active` | ADMIN | ativa ou desativa um usuário |
| `GET /admin/users`, `GET /admin/users/{id}` | ADMIN | listagem e detalhe |
| `GET /admin/solicitations`, `GET /admin/solicitations/{id}` | ADMIN | leitura de qualquer solicitação, inclusive rascunhos |
| `POST /solicitations` | CLIENT | cria um rascunho |
| `PUT /solicitations/{id}/steps/basic-data` | CLIENT dono | etapa 1 |
| `PUT /solicitations/{id}/steps/address` | CLIENT dono | etapa 2, com consulta ao ViaCEP |
| `PUT /solicitations/{id}/steps/confirmation` | CLIENT dono | etapa 3 |
| `POST /solicitations/{id}/submit` | CLIENT dono | valida tudo e muda para SUBMITTED |
| `GET /solicitations`, `GET /solicitations/{id}` | CLIENT dono | listagem e detalhe (retomar o rascunho) |
| `GET /analyst/solicitations/{id}` | ANALYST, ADMIN | detalhe, se a UF estiver no coverage |
| `POST /analyst/solicitations/{id}/start` | ANALYST, ADMIN | SUBMITTED para IN_REVIEW |
| `POST /analyst/solicitations/{id}/decide` | ANALYST, ADMIN | APPROVE ou REJECT, com comentário de 10 a 1000 caracteres |
| `GET /analyst/solicitations/search` | ANALYST, ADMIN | busca no Elasticsearch |
| `POST /admin/search/reindex` | ADMIN | regrava o índice a partir do PostgreSQL |
| `GET /admin/audit-logs` | ADMIN | trilha de auditoria |
| `GET /actuator/prometheus` | ADMIN | métricas |

A busca aceita `q`, `status`, `serviceType`, `priority`, `state` (uma ou mais UFs), `dateFrom` e `dateTo`
(data de criação), `page`, `size` (até 100) e `sort` (`createdAt`, `updatedAt`, `submittedAt`,
`preferredDate`, `estimatedValue`, `priority`, `title` ou `relevance`, com `,asc` ou `,desc`). A resposta
traz `items`, `page`, `size`, `total` e `totalPages`.

## Estrutura

```
com.atendimento
├── controller    endpoints REST
├── dto           requests e responses (records) e suas validações
├── service       regras de negócio e casos de uso
├── domain        entidades JPA e enums
├── repository    Spring Data JPA
├── search        documento, indexação e montagem de queries do Elasticsearch
├── audit         anotação @Audit, o aspect e a gravação dos registros
├── client        integração com o ViaCEP
├── security      JWT e configuração do Spring Security
├── exception     exceções e handler global
├── validation    validações reutilizáveis (senha forte, trim)
└── config        configurações gerais e criação do admin inicial
```

O código está em inglês. Mensagens da API, documentação e comentários estão em português.

## Decisões

**Wizard.** Cada etapa é validada por inteiro e salva separadamente. O `currentStep` avança a cada etapa
concluída e não volta quando o cliente edita uma etapa anterior; `4` significa pronta para submit. As regras
ficam uma única vez nas anotações dos DTOs das etapas. No submit, o `SolicitationValidator` reconstrói os
três DTOs a partir do que está salvo e valida de novo. Assim o submit também pega uma `preferredDate` que
era válida quando a etapa foi salva e já passou. As transições de status ficam na entidade `Solicitation`,
que recusa qualquer transição fora do fluxo e não aceita submit com etapa pendente.

**ViaCEP.** Fica atrás da interface `CepClient`, o que permite trocar a implementação por um stub nos testes.
CEP inexistente retorna 422 e falha do serviço retorna 503; nos dois casos a etapa não é concluída, porque a
consulta acontece antes de alterar a solicitação. A chamada é feita fora de transação, para não prender uma
conexão do banco enquanto o ViaCEP responde. Para CEP geral de cidade, que não tem rua nem bairro, o cliente
pode informá-los.

**Acesso.** A role é verificada por rota no `SecurityConfig`, com `denyAll` como padrão. O dono é verificado
na própria consulta (`findByIdAndClientId`), então a solicitação de outro cliente retorna 404 sem revelar que
existe. O coverage de UF é verificado na `ReviewerAccessPolicy`, usada no detalhe, no start, no decide e na
busca. Na busca, a UF efetiva é a interseção entre o coverage e o `state` pedido. O token só identifica o
usuário: a cada requisição a role vem do banco, e um usuário desativado perde o acesso na requisição seguinte,
sem esperar o token expirar. O coverage também é lido do banco a cada operação. Rascunhos não entram no fluxo
de avaliação; o admin os consulta pelos endpoints de leitura em `/admin/solicitations`.

**Erros.** Todos seguem a RFC 7807 (`application/problem+json`), inclusive os 401 e 403 do Spring Security e
os erros padrão do Spring, como 405 e 415, com um `code` estável e a lista `errors` com `step`, `field` e
`message`. Exemplo real de submit com as etapas 2 e 3 pendentes:

```json
{
  "status": 422,
  "code": "SOLICITATION_INCOMPLETE",
  "detail": "A solicitação não pode ser submetida: há pendências na(s) etapa(s) 2, 3.",
  "incompleteSteps": [2, 3],
  "errors": [
    { "step": 2, "field": "cep", "message": "é obrigatório" },
    { "step": 2, "field": "number", "message": "é obrigatório" },
    { "step": 3, "field": "estimatedValue", "message": "é obrigatório" },
    { "step": 3, "field": "preferredDate", "message": "é obrigatória" },
    { "step": 3, "field": "priority", "message": "é obrigatória" },
    { "step": 3, "field": "termsAccepted", "message": "os termos devem ser aceitos" }
  ]
}
```

400 quando a requisição está malformada ou um campo não respeita seu formato, 401 sem token, 403 sem
permissão, 404 inexistente ou de outro cliente, 409 para status incompatível ou alteração concorrente, 422
quando a requisição está correta mas uma regra de negócio impede a operação (CEP inexistente, submit com
pendências, analista sem UF) e 503 para dependência fora do ar. Por isso o mesmo campo pode dar 400 ao salvar
a etapa e 422 no submit: na etapa o dado enviado é inválido; no submit, o que impede é o estado salvo.

**Elasticsearch.** O PostgreSQL é a fonte da verdade. O índice é atualizado por um listener de
`SolicitationChangedEvent` que roda depois do commit, então um rollback nunca chega ao índice. Cada documento
é gravado com a versão JPA como versão externa, e uma escrita antiga nunca sobrescreve uma mais nova. Se o
Elasticsearch falhar, a operação do usuário não falha; o erro vira log e métrica, e `POST /admin/search/reindex`
regrava o índice. O índice usa um analyzer em português com remoção de acentos. O texto livre casa quando todos
os termos aparecem num mesmo campo, tolerando erro de digitação, ou quando estão espalhados entre título,
descrição e endereço; frase exata no título sobe no ranking. Os demais critérios entram como `filter`, sem
afetar a relevância. Rascunhos ficam de fora por uma lista explícita de status permitidos.

**Auditoria.** `@Audit` marca as ações críticas: cadastro e login; criação, alteração de coverage e ativação de
usuário; criação, submit, início de análise e decisão de solicitação; e reindex. O aspect roda fora da transação,
então só registra sucesso depois do commit, e grava com `REQUIRES_NEW`, para que tentativas negadas fiquem registradas
mesmo com rollback. Uma falha ao auditar não interrompe a operação. O e-mail digitado no login não é gravado,
já que às vezes contém a senha digitada no campo errado.

**Métricas.** Contadores de solicitações criadas, submetidas, em análise e decididas, tempo entre submit e
decisão, latência da busca e do ViaCEP e falhas de indexação. As tags usam apenas enums, para manter baixa a
cardinalidade.

**Testes.** Os unitários não sobem o Spring e usam relógio fixo: máquina de estados, validação das etapas,
regras de acesso, montagem da query e ordenação da busca, cadastro de usuários, política de senha e o aspect de
auditoria. O teste de integração percorre a jornada completa por HTTP, com PostgreSQL e Elasticsearch reais e o
ViaCEP substituído por um stub, incluindo a desativação de um usuário com token ainda válido.

## Limitações

- A busca é quase em tempo real: uma alteração aparece em cerca de 1 segundo. O detalhe por id vem do PostgreSQL.
- A indexação acontece na mesma requisição, depois do commit. Com volume alto, o caminho seria um outbox com
  processamento assíncrono.
- Mudar o mapping exige um índice novo. Em produção, o índice ficaria atrás de um alias.
- `dateFrom` e `dateTo` filtram pela data de criação, já que o enunciado não define qual data usar.
- Qualquer analista que cubra a UF pode decidir, não só quem iniciou a análise.
- `/actuator/prometheus` exige token de admin. Em produção, o actuator ficaria numa porta interna.
- Refresh token, recuperação de senha, anexos e notificações ficaram fora do escopo.
