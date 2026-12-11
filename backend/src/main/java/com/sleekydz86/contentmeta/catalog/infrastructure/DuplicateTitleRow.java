package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "같은 작품일 수 있는 두 작품입니다. 띄어쓰기와 대소문자를 빼고 제목이 같고 공개 연도 차이가 1년 이하입니다.")
public class DuplicateTitleRow {

    @Schema(description = "왼쪽 작품 번호입니다. 오른쪽보다 작습니다.", example = "12")
    private long leftTitleId;
    @Schema(description = "오른쪽 작품 번호입니다.", example = "130")
    private long rightTitleId;
    @Schema(description = "두 작품의 종류입니다.", example = "MOVIE")
    private String titleType = "";
    @Schema(description = "왼쪽 작품 원래 제목입니다.", example = "Parasite")
    private String leftOriginalTitle = "";
    @Schema(description = "오른쪽 작품 원래 제목입니다.", example = "parasite")
    private String rightOriginalTitle = "";
    @Schema(description = "왼쪽 작품 한국어 제목입니다. 없으면 null입니다.", example = "기생충", nullable = true)
    private String leftKoTitle;
    @Schema(description = "오른쪽 작품 한국어 제목입니다. 없으면 null입니다.", example = "기생충", nullable = true)
    private String rightKoTitle;
    @Schema(description = "왼쪽 작품 공개일입니다. 없으면 null입니다.", example = "2019-05-30", nullable = true)
    private String leftReleaseDate;
    @Schema(description = "오른쪽 작품 공개일입니다. 없으면 null입니다.", example = "2019-05-30", nullable = true)
    private String rightReleaseDate;
    @Schema(description = "왼쪽 작품에 연결된 TMDB 번호입니다. 없으면 null입니다.", example = "496243", nullable = true)
    private String leftTmdbId;
    @Schema(description = "오른쪽 작품에 연결된 TMDB 번호입니다. 없으면 null입니다.", nullable = true)
    private String rightTmdbId;
    @Schema(description = "ORIGINAL_TITLE 원래 제목이 같음, KOREAN_TITLE 한국어 제목만 같음입니다.", example = "ORIGINAL_TITLE")
    private String reason = "";

    public long getLeftTitleId() {
        return leftTitleId;
    }

    public void setLeftTitleId(long leftTitleId) {
        this.leftTitleId = leftTitleId;
    }

    public long getRightTitleId() {
        return rightTitleId;
    }

    public void setRightTitleId(long rightTitleId) {
        this.rightTitleId = rightTitleId;
    }

    public String getTitleType() {
        return titleType;
    }

    public void setTitleType(String titleType) {
        this.titleType = titleType;
    }

    public String getLeftOriginalTitle() {
        return leftOriginalTitle;
    }

    public void setLeftOriginalTitle(String leftOriginalTitle) {
        this.leftOriginalTitle = leftOriginalTitle;
    }

    public String getRightOriginalTitle() {
        return rightOriginalTitle;
    }

    public void setRightOriginalTitle(String rightOriginalTitle) {
        this.rightOriginalTitle = rightOriginalTitle;
    }

    public String getLeftKoTitle() {
        return leftKoTitle;
    }

    public void setLeftKoTitle(String leftKoTitle) {
        this.leftKoTitle = leftKoTitle;
    }

    public String getRightKoTitle() {
        return rightKoTitle;
    }

    public void setRightKoTitle(String rightKoTitle) {
        this.rightKoTitle = rightKoTitle;
    }

    public String getLeftReleaseDate() {
        return leftReleaseDate;
    }

    public void setLeftReleaseDate(String leftReleaseDate) {
        this.leftReleaseDate = leftReleaseDate;
    }

    public String getRightReleaseDate() {
        return rightReleaseDate;
    }

    public void setRightReleaseDate(String rightReleaseDate) {
        this.rightReleaseDate = rightReleaseDate;
    }

    public String getLeftTmdbId() {
        return leftTmdbId;
    }

    public void setLeftTmdbId(String leftTmdbId) {
        this.leftTmdbId = leftTmdbId;
    }

    public String getRightTmdbId() {
        return rightTmdbId;
    }

    public void setRightTmdbId(String rightTmdbId) {
        this.rightTmdbId = rightTmdbId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
