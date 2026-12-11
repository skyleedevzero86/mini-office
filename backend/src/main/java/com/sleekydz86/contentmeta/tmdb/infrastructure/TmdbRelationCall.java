package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class TmdbRelationCall extends ProcedureCall {

    private String worker;
    private String workip;
    private long titleId;
    private String relations;
    private Integer count;

    public TmdbRelationCall(String worker, String workip, long titleId, String relations) {
        super("sp_title_tmdb_relation_apply");
        this.worker = worker;
        this.workip = workip;
        this.titleId = titleId;
        this.relations = relations;
    }

    public String getWorker() {
        return worker;
    }

    public String getWorkip() {
        return workip;
    }

    public long getTitleId() {
        return titleId;
    }

    public String getRelations() {
        return relations;
    }

    public Integer getCount() {
        return count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }
}
