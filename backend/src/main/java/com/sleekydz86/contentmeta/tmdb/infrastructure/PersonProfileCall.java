package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.procedure.ProcedureCall;

public class PersonProfileCall extends ProcedureCall {

    private final String worker;
    private final String workip;
    private final long tmdbPersonId;
    private final String biography;
    private final String birthday;
    private final String deathday;
    private final String birthPlace;
    private final String knownFor;
    private final String imdbId;
    private final String works;
    private Integer count;
    private String note;

    public PersonProfileCall(String worker, String workip, long tmdbPersonId, String biography, String birthday, String deathday, String birthPlace, String knownFor, String imdbId, String works) {
        super("sp_person_tmdb_profile_apply");
        this.worker = worker;
        this.workip = workip;
        this.tmdbPersonId = tmdbPersonId;
        this.biography = biography;
        this.birthday = birthday;
        this.deathday = deathday;
        this.birthPlace = birthPlace;
        this.knownFor = knownFor;
        this.imdbId = imdbId;
        this.works = works;
    }

    public String getWorker() {
        return worker;
    }

    public String getWorkip() {
        return workip;
    }

    public long getTmdbPersonId() {
        return tmdbPersonId;
    }

    public String getBiography() {
        return biography;
    }

    public String getBirthday() {
        return birthday;
    }

    public String getDeathday() {
        return deathday;
    }

    public String getBirthPlace() {
        return birthPlace;
    }

    public String getKnownFor() {
        return knownFor;
    }

    public String getImdbId() {
        return imdbId;
    }

    public String getWorks() {
        return works;
    }

    public Integer getCount() {
        return count;
    }

    public String getNote() {
        return note;
    }

    public void setCount(Integer count) {
        this.count = count;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
