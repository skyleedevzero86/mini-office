package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "작품 기본 정보입니다.")
public class TitleRow {

    @Schema(description = "작품 ID입니다.", example = "1")
    private long titleId;
    @Schema(description = "작품 유형입니다. MOVIE는 영화, SERIES는 시리즈입니다.", example = "MOVIE", allowableValues = {"MOVIE", "SERIES"})
    private String titleType = "";
    @Schema(description = "원제입니다. 원본과 새 메타를 대조하는 기준 값이라 원본 데이터가 정하고 TMDB 반영으로 바뀌지 않습니다.", example = "유체이탈자")
    private String originalTitle = "";
    @Schema(description = "원어 코드입니다. 두 글자 언어 코드이고 모르면 비어 있습니다.", example = "ko")
    private String originalLanguage;
    @Schema(description = "최초 공개일입니다. 영화는 개봉일, 시리즈는 첫 방영일이고 모르면 비어 있습니다. 대조 기준 값이라 TMDB 반영으로 바뀌지 않습니다.", example = "2021-11-24")
    private LocalDate releaseDate;
    @Schema(description = "상영 시간입니다. 분 단위이고 시리즈이거나 모르면 비어 있습니다. 대조 기준 값이라 TMDB 반영으로 바뀌지 않습니다.", example = "108")
    private Integer runtimeMin;
    @Schema(description = "작품 상태입니다. PLANNED 공개 예정, RETURNING 방영 중, ENDED 완결, CANCELED 중단, RELEASED 공개됨입니다. 대조 기준 값이라 TMDB 반영으로 바뀌지 않습니다.", example = "RELEASED", allowableValues = {"PLANNED", "RETURNING", "ENDED", "CANCELED", "RELEASED"})
    private String status = "";
    @Schema(description = "애니메이션이면 true입니다.", example = "false")
    private boolean animation;
    @Schema(description = "인기도입니다. 원천 값을 그대로 담고 없으면 비어 있습니다.", example = "12.345")
    private BigDecimal popularity;
    @Schema(description = "평점입니다. 10점 만점이고 소수 한 자리까지이며 없으면 비어 있습니다.", example = "6.5")
    private BigDecimal voteAverage;
    @Schema(description = "평가 수입니다. 없으면 비어 있습니다.", example = "320")
    private Integer voteCount;
    @Schema(description = "TMDB 포스터 경로입니다. 빗금으로 시작하는 파일 경로이고 TMDB 반영으로 채워집니다. 없으면 비어 있습니다.", example = "/abc123.jpg")
    private String posterPath;
    @Schema(description = "메타 버전입니다. 1부터 시작하고 포스터 반영이나 현지화 편집처럼 내용이 바뀔 때마다 1씩 올라갑니다.", example = "3")
    private int metaVersion;
    @Schema(description = "이 작품을 처음 만든 원본 시스템입니다. LEGACY_MOVIES 는 구시스템 영화 표, LEGACY_TV 는 구시스템 TV 프로그램 표, LEGACY_CARTOON 은 구시스템 만화 표, MANUAL 은 운영자가 직접 등록한 작품입니다.", example = "LEGACY_MOVIES", allowableValues = {"LEGACY_MOVIES", "LEGACY_TV", "LEGACY_CARTOON", "MANUAL"})
    private String originSystem;
    @Schema(description = "원본 시스템 안에서의 키입니다. 구시스템 작품이면 그 표의 순번이라서 구시스템 데이터와 바로 맞춰 볼 수 있습니다. 원본 시스템과 이 키의 묶음은 작품마다 하나뿐입니다.", example = "1024")
    private String originKey;

    public long getTitleId() {
        return titleId;
    }

    public void setTitleId(long titleId) {
        this.titleId = titleId;
    }

    public String getTitleType() {
        return titleType;
    }

    public void setTitleType(String titleType) {
        this.titleType = titleType;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public String getOriginalLanguage() {
        return originalLanguage;
    }

    public void setOriginalLanguage(String originalLanguage) {
        this.originalLanguage = originalLanguage;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Integer getRuntimeMin() {
        return runtimeMin;
    }

    public void setRuntimeMin(Integer runtimeMin) {
        this.runtimeMin = runtimeMin;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isAnimation() {
        return animation;
    }

    public void setAnimation(boolean animation) {
        this.animation = animation;
    }

    public BigDecimal getPopularity() {
        return popularity;
    }

    public void setPopularity(BigDecimal popularity) {
        this.popularity = popularity;
    }

    public BigDecimal getVoteAverage() {
        return voteAverage;
    }

    public void setVoteAverage(BigDecimal voteAverage) {
        this.voteAverage = voteAverage;
    }

    public Integer getVoteCount() {
        return voteCount;
    }

    public void setVoteCount(Integer voteCount) {
        this.voteCount = voteCount;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public int getMetaVersion() {
        return metaVersion;
    }

    public void setMetaVersion(int metaVersion) {
        this.metaVersion = metaVersion;
    }

    public String getOriginSystem() {
        return originSystem;
    }

    public void setOriginSystem(String originSystem) {
        this.originSystem = originSystem;
    }

    public String getOriginKey() {
        return originKey;
    }

    public void setOriginKey(String originKey) {
        this.originKey = originKey;
    }
}
