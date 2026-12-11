package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class TmdbApplyRevertCall extends ProcedureCall {

    private final String worker;
    private final String workip;
    private final long titleId;
    private final int hadPoster;
    private final String posterPath;
    private final int hadImdb;
    private final int hadEn;
    private final String enTitle;
    private final String enOverview;
    private final String enSource;
    private String note;

    public TmdbApplyRevertCall(String worker, String workip, long titleId, boolean hadPoster, String posterPath, boolean hadImdb,
                               boolean hadEn, String enTitle, String enOverview, String enSource) {
        super("sp_title_tmdb_apply_revert");
        this.worker = worker;
        this.workip = workip;
        this.titleId = titleId;
        this.hadPoster = hadPoster ? 1 : 0;
        this.posterPath = posterPath;
        this.hadImdb = hadImdb ? 1 : 0;
        this.hadEn = hadEn ? 1 : 0;
        this.enTitle = enTitle;
        this.enOverview = enOverview;
        this.enSource = enSource;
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

    public int getHadPoster() {
        return hadPoster;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public int getHadImdb() {
        return hadImdb;
    }

    public int getHadEn() {
        return hadEn;
    }

    public String getEnTitle() {
        return enTitle;
    }

    public String getEnOverview() {
        return enOverview;
    }

    public String getEnSource() {
        return enSource;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
