package com.sleekydz86.contentmeta.catalog.infrastructure;

public class TitleLinkRow {

    private String provider = "";
    private String externalId = "";
    private long titleId;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getExternalId() {
        return externalId;
    }

    public void setExternalId(String externalId) {
        this.externalId = externalId;
    }

    public long getTitleId() {
        return titleId;
    }

    public void setTitleId(long titleId) {
        this.titleId = titleId;
    }
}
