package com.sleekydz86.contentmeta.migration.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "검증이 남긴 이관 문제 한 건입니다. migration_issue 테이블 행입니다.")
public class IssueRow {

    @Schema(description = "문제 번호입니다.", example = "501")
    private long issueId;
    @Schema(description = "원본 레거시 테이블입니다. movies 는 영화, MergedTVShow 는 TV, cartoon_video 는 애니입니다.", example = "movies", allowableValues = {"movies", "MergedTVShow", "cartoon_video"})
    private String sourceTable = "";
    @Schema(description = "원본 행의 레거시 순번을 글자로 바꾼 값입니다.", example = "2")
    private String sourceKey = "";
    @Schema(description = "문제 종류입니다. REQUIRED_MISSING 필수값 누락, INVALID_FORMAT 날짜나 상영 시간 형식 오류, DUPLICATE_SOURCE_KEY 같은 제목과 개봉일의 영화 중복, DUPLICATE_EXTERNAL_ID 같은 TMDB TV 번호 중복, CODE_MAPPING_FAILED 국가나 상태 코드 대응 실패, EXTERNAL_ID_MISSING 외부 표준 번호 없음, EPISODE_RANGE_INVALID 애니 화수 범위 해석 실패, PERSON_NAME_ONLY 이름만 있는 인물입니다. PERSON_NAME_ONLY 는 테이블에 정해져 있지만 지금 검증 프로시저는 남기지 않습니다.", example = "EXTERNAL_ID_MISSING", allowableValues = {"REQUIRED_MISSING", "INVALID_FORMAT", "DUPLICATE_SOURCE_KEY", "DUPLICATE_EXTERNAL_ID", "CODE_MAPPING_FAILED", "EXTERNAL_ID_MISSING", "PERSON_NAME_ONLY", "EPISODE_RANGE_INVALID"})
    private String issueType = "";
    @Schema(description = "심각도입니다. ERROR 는 그 원본 행을 적재하지 않고, INFO 는 적재하면서 안내만 남깁니다.", example = "INFO", allowableValues = {"ERROR", "INFO"})
    private String severity = "";
    @Schema(description = "문제 사유를 한국어로 적은 문장입니다.", example = "레거시에 TMDB·KOBIS ID가 없습니다. 외부 ID 매칭 대기로 적재합니다.")
    private String message = "";

    public long getIssueId() {
        return issueId;
    }

    public void setIssueId(long issueId) {
        this.issueId = issueId;
    }

    public String getSourceTable() {
        return sourceTable;
    }

    public void setSourceTable(String sourceTable) {
        this.sourceTable = sourceTable;
    }

    public String getSourceKey() {
        return sourceKey;
    }

    public void setSourceKey(String sourceKey) {
        this.sourceKey = sourceKey;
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

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

}
