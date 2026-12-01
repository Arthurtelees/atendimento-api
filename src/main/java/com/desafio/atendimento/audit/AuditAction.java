package com.desafio.atendimento.audit;

public enum AuditAction {
    AUTH_REGISTER("USER"),
    AUTH_LOGIN("USER"),
    USER_CREATE("USER"),
    USER_COVERAGE_UPDATE("USER"),
    SOLICITATION_CREATE("SOLICITATION"),
    SOLICITATION_SUBMIT("SOLICITATION"),
    SOLICITATION_START_REVIEW("SOLICITATION"),
    SOLICITATION_DECIDE("SOLICITATION"),
    SEARCH_REINDEX("SEARCH_INDEX");

    private final String resourceType;

    AuditAction(String resourceType) {
        this.resourceType = resourceType;
    }

    public String resourceType() {
        return resourceType;
    }
}
