package com.sleekydz86.contentmeta.catalog.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class PersonMatchCall extends ProcedureCall {

    private final String worker;
    private final String workip;
    private final long legacyPersonId;
    private final long tmdbPersonId;
    private final String decision;

    public PersonMatchCall(String worker, String workip, long legacyPersonId, long tmdbPersonId, String decision) {
        super("sp_person_match_review");
        this.worker = worker;
        this.workip = workip;
        this.legacyPersonId = legacyPersonId;
        this.tmdbPersonId = tmdbPersonId;
        this.decision = decision;
    }

    public String getWorker() {
        return worker;
    }

    public String getWorkip() {
        return workip;
    }

    public long getLegacyPersonId() {
        return legacyPersonId;
    }

    public long getTmdbPersonId() {
        return tmdbPersonId;
    }

    public String getDecision() {
        return decision;
    }
}
