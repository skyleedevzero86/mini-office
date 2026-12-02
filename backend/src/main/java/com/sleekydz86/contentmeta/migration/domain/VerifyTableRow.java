package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "원본 테이블 하나의 대조 결과입니다. migration_verify 테이블 행입니다.")
public class VerifyTableRow {

    @Schema(description = "원본 레거시 테이블입니다. movies 는 영화, MergedTVShow 는 TV, cartoon_video 는 애니입니다.", example = "movies", allowableValues = {"movies", "MergedTVShow", "cartoon_video"})
    private String sourceTable = "";
    @Schema(description = "원본 적재 대상 건수입니다. 검증 오류 ERROR 행은 뺍니다.", example = "10000")
    private int sourceCount;
    @Schema(description = "새 작품 건수입니다. 상태가 DELETED 인 작품은 뺍니다.", example = "10000")
    private int targetCount;
    @Schema(description = "원본 적재 대상에는 있고 새 작품에는 없는 건수입니다.", example = "0")
    private int missingCount;
    @Schema(description = "양쪽에 다 있지만 원제, 개봉일, 상영 시간, 상태로 만든 내용 지문이 다른 건수입니다.", example = "0")
    private int mismatchCount;
    @Schema(description = "원본 적재 대상에는 없는데 새 작품에 DELETED 가 아닌 채 남은 건수입니다. 원본 삭제를 따라가지 못했거나 지금 ERROR 가 된 행입니다.", example = "0")
    private int orphanCount;

    public String getSourceTable() {
        return sourceTable;
    }

    public void setSourceTable(String sourceTable) {
        this.sourceTable = sourceTable;
    }

    public int getSourceCount() {
        return sourceCount;
    }

    public void setSourceCount(int sourceCount) {
        this.sourceCount = sourceCount;
    }

    public int getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(int targetCount) {
        this.targetCount = targetCount;
    }

    public int getMissingCount() {
        return missingCount;
    }

    public void setMissingCount(int missingCount) {
        this.missingCount = missingCount;
    }

    public int getMismatchCount() {
        return mismatchCount;
    }

    public void setMismatchCount(int mismatchCount) {
        this.mismatchCount = mismatchCount;
    }

    public int getOrphanCount() {
        return orphanCount;
    }

    public void setOrphanCount(int orphanCount) {
        this.orphanCount = orphanCount;
    }

}
