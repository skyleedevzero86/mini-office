package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class TmdbEpisodeCreditCall extends ProcedureCall {

    private String worker;
    private String workip;
    private long titleId;
    private int seasonNo;
    private String credits;
    private Integer count;

    public TmdbEpisodeCreditCall(String worker, String workip, long titleId, int seasonNo, String credits) {
        super("sp_title_tmdb_episode_credit_apply");
        this.worker = worker;
        this.workip = workip;
        this.titleId = titleId;
        this.seasonNo = seasonNo;
        this.credits = credits;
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

    public int getSeasonNo() {
        return seasonNo;
    }

    public String getCredits() {
        return credits;
    }

    public Integer getCount() {
        return count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }
}
