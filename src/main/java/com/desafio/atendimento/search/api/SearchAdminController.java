package com.desafio.atendimento.search.api;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.search.SolicitationIndexer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/admin/search")
@Tag(name = "Admin - Busca")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class SearchAdminController {

    private final SolicitationIndexer indexer;

    public SearchAdminController(SolicitationIndexer indexer) {
        this.indexer = indexer;
    }

    @PostMapping("/reindex")
    @Operation(summary = "Recria o índice a partir do PostgreSQL (fonte da verdade)")
    public Map<String, Long> reindex() {
        return Map.of("indexed", indexer.reindexAll());
    }
}
