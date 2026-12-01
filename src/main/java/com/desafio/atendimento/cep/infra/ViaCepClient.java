package com.desafio.atendimento.cep.infra;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.desafio.atendimento.cep.CepAddress;
import com.desafio.atendimento.cep.CepLookup;
import com.desafio.atendimento.cep.CepServiceUnavailableException;
import com.desafio.atendimento.user.domain.Uf;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Adaptador do ViaCEP. Timeouts curtos: o usuário está esperando a resposta do wizard,
 * então é melhor falhar rápido (503) do que prender a thread.
 */
@Component
public class ViaCepClient implements CepLookup {

    private static final Logger log = LoggerFactory.getLogger(ViaCepClient.class);

    private final RestClient client;
    private final MeterRegistry registry;

    public ViaCepClient(RestClient.Builder builder, ViaCepProperties properties, MeterRegistry registry) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());
        this.client = builder.baseUrl(properties.baseUrl()).requestFactory(factory).build();
        this.registry = registry;
    }

    /** Métrica {@code cep_lookups_seconds{outcome=found|not_found|unavailable}}: saúde da dependência externa. */
    @Override
    public Optional<CepAddress> lookup(String cep) {
        Timer.Sample sample = Timer.start(registry);
        String outcome = "unavailable";
        try {
            Optional<CepAddress> result = doLookup(cep);
            outcome = result.isPresent() ? "found" : "not_found";
            return result;
        } finally {
            sample.stop(Timer.builder("cep.lookups")
                    .description("Consultas ao ViaCEP")
                    .tag("outcome", outcome)
                    .register(registry));
        }
    }

    private Optional<CepAddress> doLookup(String cep) {
        try {
            ViaCepResponse body = client.get().uri("/{cep}/json/", cep).retrieve().body(ViaCepResponse.class);
            if (body == null || body.notFound()) {
                return Optional.empty();
            }
            return Optional.of(new CepAddress(cep, body.logradouro(), body.bairro(), body.localidade(),
                    Uf.valueOf(body.uf())));
        } catch (HttpClientErrorException.BadRequest e) {
            // ViaCEP responde 400 para formato inválido: equivale a "CEP não existe"
            return Optional.empty();
        } catch (RestClientException | IllegalArgumentException e) {
            log.warn("Falha ao consultar ViaCEP para o CEP {}: {}", cep, e.toString());
            throw new CepServiceUnavailableException(e);
        }
    }

    /** Contrato do ViaCEP; {@code erro} vem como {@code true} ou {@code "true"} conforme a versão da API. */
    record ViaCepResponse(String cep, String logradouro, String bairro, String localidade, String uf, String erro) {

        boolean notFound() {
            return "true".equalsIgnoreCase(erro) || uf == null;
        }
    }
}
