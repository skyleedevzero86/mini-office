package com.sleekydz86.contentmeta.dashboard.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "새 메타와 원본 테이블의 건수 요약입니다.")
public class OverviewRow {

    @Schema(description = "삭제된 상태를 뺀 작품 수입니다.", example = "1500")
    private int totalTitles;
    @Schema(description = "삭제된 상태를 뺀 영화 수입니다.", example = "1000")
    private int movieCount;
    @Schema(description = "삭제된 상태를 뺀 시리즈 수입니다.", example = "500")
    private int seriesCount;
    @Schema(description = "삭제된 상태를 뺀 애니메이션 작품 수입니다.", example = "200")
    private int animationCount;
    @Schema(description = "원본에서 삭제되어 상태가 DELETED인 작품 수입니다.", example = "3")
    private int deletedCount;
    @Schema(description = "시즌 수입니다.", example = "800")
    private int seasonCount;
    @Schema(description = "회차 수입니다.", example = "9000")
    private int episodeCount;
    @Schema(description = "인물 수입니다.", example = "4000")
    private int personCount;
    @Schema(description = "외부 ID 없이 이름만으로 만든 인물 수입니다. 동명이인 확인이 필요한 인물입니다.", example = "3500")
    private int nameOnlyPersonCount;
    @Schema(description = "외부 ID가 하나 이상 연결된 작품 수입니다. 삭제된 상태는 뺍니다.", example = "600")
    private int titlesWithExternalId;
    @Schema(description = "한국어 현지화가 있는 작품 수입니다. 삭제된 상태는 뺍니다.", example = "1490")
    private int titlesWithKo;
    @Schema(description = "원본 레거시 테이블 movies, MergedTVShow, cartoon_video의 행 수를 더한 값입니다.", example = "1510")
    private int legacyRows;
    @Schema(description = "원본에서 바뀌었지만 아직 새 메타에 반영하지 않은 변경 건수입니다.", example = "4")
    private int pendingChanges;
    @Schema(description = "아직 반영하지 않은 변경 가운데 가장 오래된 변경 시각입니다. 밀린 변경이 없으면 비어 있습니다.", example = "2026-12-02T15:00:00")
    private LocalDateTime oldestPendingChangeAt;

    public int getTotalTitles() {
        return totalTitles;
    }

    public void setTotalTitles(int totalTitles) {
        this.totalTitles = totalTitles;
    }

    public int getMovieCount() {
        return movieCount;
    }

    public void setMovieCount(int movieCount) {
        this.movieCount = movieCount;
    }

    public int getSeriesCount() {
        return seriesCount;
    }

    public void setSeriesCount(int seriesCount) {
        this.seriesCount = seriesCount;
    }

    public int getAnimationCount() {
        return animationCount;
    }

    public void setAnimationCount(int animationCount) {
        this.animationCount = animationCount;
    }

    public int getDeletedCount() {
        return deletedCount;
    }

    public void setDeletedCount(int deletedCount) {
        this.deletedCount = deletedCount;
    }

    public int getSeasonCount() {
        return seasonCount;
    }

    public void setSeasonCount(int seasonCount) {
        this.seasonCount = seasonCount;
    }

    public int getEpisodeCount() {
        return episodeCount;
    }

    public void setEpisodeCount(int episodeCount) {
        this.episodeCount = episodeCount;
    }

    public int getPersonCount() {
        return personCount;
    }

    public void setPersonCount(int personCount) {
        this.personCount = personCount;
    }

    public int getNameOnlyPersonCount() {
        return nameOnlyPersonCount;
    }

    public void setNameOnlyPersonCount(int nameOnlyPersonCount) {
        this.nameOnlyPersonCount = nameOnlyPersonCount;
    }

    public int getTitlesWithExternalId() {
        return titlesWithExternalId;
    }

    public void setTitlesWithExternalId(int titlesWithExternalId) {
        this.titlesWithExternalId = titlesWithExternalId;
    }

    public int getTitlesWithKo() {
        return titlesWithKo;
    }

    public void setTitlesWithKo(int titlesWithKo) {
        this.titlesWithKo = titlesWithKo;
    }

    public int getLegacyRows() {
        return legacyRows;
    }

    public void setLegacyRows(int legacyRows) {
        this.legacyRows = legacyRows;
    }

    public int getPendingChanges() {
        return pendingChanges;
    }

    public void setPendingChanges(int pendingChanges) {
        this.pendingChanges = pendingChanges;
    }

    public LocalDateTime getOldestPendingChangeAt() {
        return oldestPendingChangeAt;
    }

    public void setOldestPendingChangeAt(LocalDateTime oldestPendingChangeAt) {
        this.oldestPendingChangeAt = oldestPendingChangeAt;
    }

}
