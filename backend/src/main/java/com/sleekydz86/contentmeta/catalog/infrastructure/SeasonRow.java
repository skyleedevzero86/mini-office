package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "시리즈 작품의 시즌 하나입니다.")
public class SeasonRow {

    @Schema(description = "시즌 ID입니다.", example = "10")
    private long seasonId;
    @Schema(description = "시즌 번호입니다. 0은 스페셜입니다.", example = "1")
    private int seasonNo;
    @Schema(description = "시즌 이름입니다. 없으면 비어 있습니다.", example = "시즌 1")
    private String seasonName;
    @Schema(description = "시즌 첫 방영일입니다. 모르면 비어 있습니다.", example = "2021-09-17")
    private LocalDate airDate;
    @Schema(description = "원천이 알려 준 회차 수입니다. 모르면 비어 있습니다.", example = "9")
    private Integer episodeCount;
    @Schema(description = "새 메타에 실제로 들어 있는 회차 수입니다.", example = "9")
    private int loadedEpisodes;

    public long getSeasonId() {
        return seasonId;
    }

    public void setSeasonId(long seasonId) {
        this.seasonId = seasonId;
    }

    public int getSeasonNo() {
        return seasonNo;
    }

    public void setSeasonNo(int seasonNo) {
        this.seasonNo = seasonNo;
    }

    public String getSeasonName() {
        return seasonName;
    }

    public void setSeasonName(String seasonName) {
        this.seasonName = seasonName;
    }

    public LocalDate getAirDate() {
        return airDate;
    }

    public void setAirDate(LocalDate airDate) {
        this.airDate = airDate;
    }

    public Integer getEpisodeCount() {
        return episodeCount;
    }

    public void setEpisodeCount(Integer episodeCount) {
        this.episodeCount = episodeCount;
    }

    public int getLoadedEpisodes() {
        return loadedEpisodes;
    }

    public void setLoadedEpisodes(int loadedEpisodes) {
        this.loadedEpisodes = loadedEpisodes;
    }

}
