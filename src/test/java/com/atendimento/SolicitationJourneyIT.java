package com.atendimento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.atendimento.client.CepAddress;
import com.atendimento.client.CepClient;
import com.atendimento.domain.Uf;
import com.atendimento.search.SolicitationDocument;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Jornada completa via HTTP com PostgreSQL e Elasticsearch reais (Testcontainers).
 * Só o ViaCEP é substituído por um stub.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.security.jwt.secret=integration-test-secret-0123456789abcdef",
        "app.bootstrap-admin.email=admin@it.com",
        "app.bootstrap-admin.password=Admin12345" })
class SolicitationJourneyIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static ElasticsearchContainer elasticsearch =
            new ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:8.18.2")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
                    .withEnv("action.auto_create_index", "-solicitations*,+*");

    @TestConfiguration
    static class CepStub {

        @Bean
        @Primary
        CepClient stubCepClient() {
            return cep -> switch (cep) {
                case "01001000" -> Optional.of(new CepAddress(cep, "Praça da Sé", "Sé", "São Paulo", Uf.SP));
                case "30130010" -> Optional.of(new CepAddress(cep, "Praça Sete de Setembro", "Centro", "Belo Horizonte", Uf.MG));
                default -> Optional.empty();
            };
        }
    }

    @Autowired
    TestRestTemplate http;

    @Autowired
    ElasticsearchOperations elastic;

    @Test
    @SuppressWarnings("unchecked")
    void fullJourneyFromClientToAnalystWithSearchAndAudit() {
        String admin = login("admin@it.com", "Admin12345");
        createAnalyst(admin, "ana.sp@it.com", List.of("SP"));
        createAnalyst(admin, "marcos.mg@it.com", List.of("MG"));
        String analystSp = login("ana.sp@it.com", "Senha123");
        String analystMg = login("marcos.mg@it.com", "Senha123");

        // role enviada no cadastro é ignorada
        JsonNode registered = call(HttpMethod.POST, "/auth/register", Map.of(
                "name", "Maria", "email", "maria@it.com", "password", "Senha123", "role", "ADMIN"), null, 201);
        assertThat(registered.get("role").asText()).isEqualTo("CLIENT");
        String client = login("maria@it.com", "Senha123");

        String id = call(HttpMethod.POST, "/solicitations", null, client, 201).get("id").asText();
        String base = "/solicitations/" + id;
        JsonNode incomplete = call(HttpMethod.POST, base + "/submit", null, client, 422);
        assertThat(incomplete.get("code").asText()).isEqualTo("SOLICITATION_INCOMPLETE");
        assertThat(incomplete.get("incompleteSteps").toString()).isEqualTo("[1,2,3]");
        assertThat(incomplete.get("errors").findValuesAsText("field")).contains("title", "cep", "termsAccepted");

        // wizard
        JsonNode step1 = call(HttpMethod.PUT, base + "/steps/basic-data", Map.of("serviceType", "INSTALLATION",
                "title", "  Instalação de ar-condicionado  ",
                "description", "Instalar split de 12000 BTUs no quarto do casal."), client, 200);
        assertThat(step1.at("/basicData/title").asText()).isEqualTo("Instalação de ar-condicionado");
        assertThat(step1.get("currentStep").asInt()).isEqualTo(2);

        call(HttpMethod.PUT, base + "/steps/address", Map.of("cep", "00000-000", "number", "1"), client, 422);
        JsonNode step2 = call(HttpMethod.PUT, base + "/steps/address",
                Map.of("cep", "01001-000", "number", "12A"), client, 200);
        assertThat(step2.at("/address/city").asText()).isEqualTo("São Paulo");
        assertThat(step2.at("/address/state").asText()).isEqualTo("SP");

        call(HttpMethod.PUT, base + "/steps/confirmation", Map.of("priority", "HIGH", "preferredDate", "2099-01-15",
                "estimatedValue", 50, "termsAccepted", true), client, 400);
        JsonNode step3 = call(HttpMethod.PUT, base + "/steps/confirmation", Map.of("priority", "HIGH",
                "preferredDate", "2099-01-15", "estimatedValue", 350.0, "termsAccepted", true), client, 200);
        assertThat(step3.get("currentStep").asInt()).isEqualTo(4);

        JsonNode submitted = call(HttpMethod.POST, base + "/submit", null, client, 200);
        assertThat(submitted.get("status").asText()).isEqualTo("SUBMITTED");
        call(HttpMethod.PUT, base + "/steps/basic-data", Map.of("serviceType", "INSPECTION", "title", "Outro",
                "description", "Tentativa de edição após o submit."), client, 409);

        // dono e coverage
        String joaoId = call(HttpMethod.POST, "/auth/register",
                Map.of("name", "João", "email", "joao@it.com", "password", "Senha123"), null, 201).get("id").asText();
        String joao = login("joao@it.com", "Senha123");
        call(HttpMethod.GET, base, null, joao, 404);

        // usuário desativado perde o acesso na requisição seguinte, mesmo com o token ainda válido
        call(HttpMethod.PUT, "/admin/users/" + joaoId + "/active", Map.of("active", false), admin, 200);
        call(HttpMethod.GET, "/solicitations", null, joao, 401);
        call(HttpMethod.POST, "/auth/login", Map.of("email", "joao@it.com", "password", "Senha123"), null, 401);
        String adminId = call(HttpMethod.GET, "/admin/users?role=ADMIN", null, admin, 200).at("/items/0/id").asText();
        call(HttpMethod.PUT, "/admin/users/" + adminId + "/active", Map.of("active", false), admin, 422);

        String analystPath = "/analyst/solicitations/" + id;
        call(HttpMethod.GET, analystPath, null, analystMg, 403);
        call(HttpMethod.POST, analystPath + "/start", null, analystMg, 403);
        call(HttpMethod.GET, analystPath, null, client, 403);

        // busca com UF forçada ao coverage; rascunhos nunca aparecem
        String draftId = call(HttpMethod.POST, "/solicitations", null, client, 201).get("id").asText();
        call(HttpMethod.PUT, "/solicitations/" + draftId + "/steps/basic-data", Map.of("serviceType", "INSTALLATION",
                "title", "Instalação de rascunho", "description", "Rascunho que não pode aparecer na busca."), client, 200);
        refreshIndex();
        assertThat(searchIds(analystSp, "q=instalacao")).contains(id);
        assertThat(searchIds(analystSp, "state=MG")).isEmpty();
        assertThat(searchIds(analystMg, "q=instalacao")).doesNotContain(id);
        assertThat(searchIds(analystMg, "state=SP")).isEmpty();
        assertThat(searchIds(admin, "state=SP&priority=HIGH")).contains(id);
        assertThat(searchIds(admin, "q=rascunho")).isEmpty();
        assertThat(searchIds(admin, "status=DRAFT")).isEmpty();

        // admin lê qualquer solicitação, inclusive rascunhos, sem passar pelo fluxo de avaliação
        String adminPath = "/admin/solicitations";
        assertThat(call(HttpMethod.GET, adminPath + "/" + draftId, null, admin, 200).get("status").asText())
                .isEqualTo("DRAFT");
        call(HttpMethod.GET, "/analyst/solicitations/" + draftId, null, admin, 404);
        call(HttpMethod.GET, adminPath + "/" + draftId, null, analystSp, 403);
        call(HttpMethod.GET, adminPath + "/" + draftId, null, client, 403);
        call(HttpMethod.GET, adminPath + "/" + UUID.randomUUID(), null, admin, 404);
        String clientId = registered.get("id").asText();
        JsonNode drafts = call(HttpMethod.GET, adminPath + "?status=DRAFT&clientId=" + clientId, null, admin, 200);
        assertThat(drafts.get("items").findValuesAsText("id")).containsExactly(draftId);
        assertThat(call(HttpMethod.GET, adminPath + "?state=SP", null, admin, 200).get("items")
                .findValuesAsText("id")).containsExactly(id);

        // análise
        Map<String, String> approve = Map.of("decision", "APPROVE", "comment", "Documentação conferida, aprovado.");
        call(HttpMethod.POST, analystPath + "/decide", approve, analystSp, 409);
        assertThat(call(HttpMethod.POST, analystPath + "/start", null, analystSp, 200).get("status").asText())
                .isEqualTo("IN_REVIEW");
        call(HttpMethod.POST, analystPath + "/decide", Map.of("decision", "APPROVE", "comment", "curto"), analystSp, 400);
        JsonNode decided = call(HttpMethod.POST, analystPath + "/decide", approve, analystSp, 200);
        assertThat(decided.get("status").asText()).isEqualTo("APPROVED");

        assertThat(call(HttpMethod.GET, base, null, client, 200).at("/review/comment").asText())
                .isEqualTo("Documentação conferida, aprovado.");
        refreshIndex();
        assertThat(searchIds(analystSp, "status=APPROVED")).contains(id);

        // reindex não apaga o índice nem regride documentos
        call(HttpMethod.POST, "/admin/search/reindex", null, admin, 200);
        Map<String, Object> properties = (Map<String, Object>) elastic.indexOps(SolicitationDocument.class)
                .getMapping().get("properties");
        assertThat(properties.get("status")).isEqualTo(Map.of("type", "keyword"));
        assertThat(properties.get("state")).isEqualTo(Map.of("type", "keyword"));
        assertThat(searchIds(analystSp, "status=APPROVED")).contains(id);
        assertThat(searchIds(admin, "q=rascunho")).isEmpty();

        // auditoria
        JsonNode audit = call(HttpMethod.GET, "/admin/audit-logs?resourceId=" + id + "&size=50", null, admin, 200);
        List<String> entries = audit.get("items").findValuesAsText("action").stream().toList();
        List<String> outcomes = audit.get("items").findValuesAsText("outcome");
        assertThat(entries).contains("SOLICITATION_CREATE", "SOLICITATION_SUBMIT", "SOLICITATION_START_REVIEW",
                "SOLICITATION_DECIDE");
        assertThat(outcomes).contains("SUCCESS", "FAILURE");
        assertThat(audit.get("items").findValuesAsText("errorCode"))
                .contains("SOLICITATION_INCOMPLETE", "FORBIDDEN", "INVALID_STATUS");
    }

    private JsonNode call(HttpMethod method, String path, Object body, String token, int expectedStatus) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        ResponseEntity<JsonNode> response = http.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
        assertThat(response.getStatusCode().value())
                .as("%s %s → %s", method, path, response.getBody())
                .isEqualTo(expectedStatus);
        return response.getBody();
    }

    private String login(String email, String password) {
        return call(HttpMethod.POST, "/auth/login", Map.of("email", email, "password", password), null, 200)
                .get("accessToken").asText();
    }

    private void createAnalyst(String adminToken, String email, List<String> ufs) {
        call(HttpMethod.POST, "/admin/users", Map.of("name", "Analista " + UUID.randomUUID().toString().substring(0, 4),
                "email", email, "password", "Senha123", "role", "ANALYST", "coverageUfs", ufs), adminToken, 201);
    }

    private List<String> searchIds(String token, String query) {
        JsonNode page = call(HttpMethod.GET, "/analyst/solicitations/search?" + query, null, token, 200);
        return page.get("items").findValuesAsText("id");
    }

    /** O índice é near-real-time; o refresh evita esperas no teste. */
    private void refreshIndex() {
        elastic.indexOps(SolicitationDocument.class).refresh();
    }
}
