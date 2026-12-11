package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "작품에 저장한 TMDB 비슷한 작품이나 추천 작품 하나입니다.")
public class TmdbRelationView {

    @Schema(description = "SIMILAR 비슷한 작품, RECOMMENDATION 추천 작품입니다.", example = "SIMILAR")
    private String relationType = "";
    @Schema(description = "상대 작품 종류입니다. MOVIE 영화, TV 시리즈입니다.", example = "TV")
    private String targetKind = "";
    @Schema(description = "상대 작품의 TMDB 번호입니다.", example = "1402")
    private long targetTmdbId;
    @Schema(description = "상대 작품 제목입니다.", example = "워킹 데드")
    private String targetTitle = "";
    @Schema(description = "상대 작품 원래 제목입니다.", nullable = true)
    private String originalTitle;
    @Schema(description = "TMDB 포스터 경로입니다.", nullable = true)
    private String posterPath;
    @Schema(description = "공개일입니다.", example = "2010-10-31", nullable = true)
    private String releaseDate;
    @Schema(description = "TMDB 평점입니다.", example = "8.1", nullable = true)
    private Double voteAverage;
    @Schema(description = "TMDB가 알려 준 순서입니다.", example = "1")
    private int rankNo;
    @Schema(description = "상대 작품이 우리 작품에도 있으면 그 작품 번호입니다. 없으면 null입니다.", nullable = true)
    private Long internalTitleId;

    public String getRelationType() {
        return relationType;
    }

    public void setRelationType(String relationType) {
        this.relationType = relationType;
    }

    public String getTargetKind() {
        return targetKind;
    }

    public void setTargetKind(String targetKind) {
        this.targetKind = targetKind;
    }

    public long getTargetTmdbId() {
        return targetTmdbId;
    }

    public void setTargetTmdbId(long targetTmdbId) {
        this.targetTmdbId = targetTmdbId;
    }

    public String getTargetTitle() {
        return targetTitle;
    }

    public void setTargetTitle(String targetTitle) {
        this.targetTitle = targetTitle;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(String releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Double getVoteAverage() {
        return voteAverage;
    }

    public void setVoteAverage(Double voteAverage) {
        this.voteAverage = voteAverage;
    }

    public int getRankNo() {
        return rankNo;
    }

    public void setRankNo(int rankNo) {
        this.rankNo = rankNo;
    }

    public Long getInternalTitleId() {
        return internalTitleId;
    }

    public void setInternalTitleId(Long internalTitleId) {
        this.internalTitleId = internalTitleId;
    }
}
