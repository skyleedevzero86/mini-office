package com.sleekydz86.contentmeta.migration.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "원본 테이블, 문제 종류, 심각도별 이관 문제 건수입니다.")
public class IssueSummaryRow {

    @Schema(description = "원본 레거시 테이블입니다. movies 는 영화, MergedTVShow 는 TV, cartoon_video 는 애니입니다.", example = "movies", allowableValues = {"movies", "MergedTVShow", "cartoon_video"})
    private String sourceTable = "";
    @Schema(description = "문제 종류입니다. 값과 뜻은 이관 문제 목록의 issueType 과 같습니다.", example = "EXTERNAL_ID_MISSING", allowableValues = {"REQUIRED_MISSING", "INVALID_FORMAT", "DUPLICATE_SOURCE_KEY", "DUPLICATE_EXTERNAL_ID", "CODE_MAPPING_FAILED", "EXTERNAL_ID_MISSING", "PERSON_NAME_ONLY", "EPISODE_RANGE_INVALID"})
    private String issueType = "";
    @Schema(description = "심각도입니다. ERROR 는 적재 제외, INFO 는 적재하고 안내입니다.", example = "INFO", allowableValues = {"ERROR", "INFO"})
    private String severity = "";
    @Schema(description = "이 묶음에 속한 문제 건수입니다.", example = "38")
    private int cnt;

    public String getSourceTable() {
        return sourceTable;
    }

    public void setSourceTable(String sourceTable) {
        this.sourceTable = sourceTable;
    }

    public String getIssueType() {
        return issueType;
    }

    public void setIssueType(String issueType) {
        this.issueType = issueType;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public int getCnt() {
        return cnt;
    }

    public void setCnt(int cnt) {
        this.cnt = cnt;
    }

}
