package com.sleekydz86.contentmeta.catalog.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;
import java.time.LocalDate;

public class EpisodeCudCall extends ProcedureCall {

    private String operation;
    private String worker;
    private String workip;
    private long titleId;
    private int seasonNo;
    private int episodeNo;
    private String episodeName;
    private LocalDate airDate;
    private Integer runtimeMin;
    private String seasonName;
    private LocalDate seasonAirDate;
    private Integer seasonEpisodeCount;
    private int dropEmptySeason;

    public EpisodeCudCall(String operation, String worker, String workip, long titleId, int seasonNo, int episodeNo, String episodeName, LocalDate airDate, Integer runtimeMin, String seasonName, LocalDate seasonAirDate, Integer seasonEpisodeCount, int dropEmptySeason) {
        super("sp_episode_cud");
        this.operation = operation;
        this.worker = worker;
        this.workip = workip;
        this.titleId = titleId;
        this.seasonNo = seasonNo;
        this.episodeNo = episodeNo;
        this.episodeName = episodeName;
        this.airDate = airDate;
        this.runtimeMin = runtimeMin;
        this.seasonName = seasonName;
        this.seasonAirDate = seasonAirDate;
        this.seasonEpisodeCount = seasonEpisodeCount;
        this.dropEmptySeason = dropEmptySeason;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }

    public String getWorker() {
        return worker;
    }

    public void setWorker(String worker) {
        this.worker = worker;
    }

    public String getWorkip() {
        return workip;
    }

    public void setWorkip(String workip) {
        this.workip = workip;
    }

    public long getTitleId() {
        return titleId;
    }

    public void setTitleId(long titleId) {
        this.titleId = titleId;
    }

    public int getSeasonNo() {
        return seasonNo;
    }

    public void setSeasonNo(int seasonNo) {
        this.seasonNo = seasonNo;
    }

    public int getEpisodeNo() {
        return episodeNo;
    }

    public void setEpisodeNo(int episodeNo) {
        this.episodeNo = episodeNo;
    }

    public String getEpisodeName() {
        return episodeName;
    }

    public void setEpisodeName(String episodeName) {
        this.episodeName = episodeName;
    }

    public LocalDate getAirDate() {
        return airDate;
    }

    public void setAirDate(LocalDate airDate) {
        this.airDate = airDate;
    }

    public Integer getRuntimeMin() {
        return runtimeMin;
    }

    public void setRuntimeMin(Integer runtimeMin) {
        this.runtimeMin = runtimeMin;
    }

    public String getSeasonName() {
        return seasonName;
    }

    public void setSeasonName(String seasonName) {
        this.seasonName = seasonName;
    }

    public LocalDate getSeasonAirDate() {
        return seasonAirDate;
    }

    public void setSeasonAirDate(LocalDate seasonAirDate) {
        this.seasonAirDate = seasonAirDate;
    }

    public Integer getSeasonEpisodeCount() {
        return seasonEpisodeCount;
    }

    public void setSeasonEpisodeCount(Integer seasonEpisodeCount) {
        this.seasonEpisodeCount = seasonEpisodeCount;
    }

    public int getDropEmptySeason() {
        return dropEmptySeason;
    }

    public void setDropEmptySeason(int dropEmptySeason) {
        this.dropEmptySeason = dropEmptySeason;
    }
}
