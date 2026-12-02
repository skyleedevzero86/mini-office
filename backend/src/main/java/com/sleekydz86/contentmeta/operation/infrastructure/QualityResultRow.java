package com.sleekydz86.contentmeta.operation.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "데이터 품질 규칙 하나의 점검 결과입니다.")
public class QualityResultRow {

    @Schema(description = "규칙 코드입니다. DQ001 IMDB 번호 형식, DQ002 TMDB와 KOBIS 번호 형식, DQ003 외부 번호 없는 작품, DQ004 한국어 현지화 누락, DQ005 시즌 없는 시리즈, DQ006 에피소드 번호 빠짐, DQ007 이름만 있는 인물, DQ008 출연진 없는 영화, DQ009 10분 넘게 반영되지 않은 레거시 변경입니다.", example = "DQ004", allowableValues = {"DQ001", "DQ002", "DQ003", "DQ004", "DQ005", "DQ006", "DQ007", "DQ008", "DQ009"})
    private String ruleCode = "";
    @Schema(description = "규칙 이름입니다.", example = "한국어 현지화 누락")
    private String ruleName = "";
    @Schema(description = "규칙 심각도입니다. HIGH 는 바로 확인, LOW 는 주간 정리입니다.", example = "HIGH", allowableValues = {"HIGH", "LOW"})
    private String severity = "";
    @Schema(description = "위반 건수입니다.", example = "3")
    private int violationCount;
    @Schema(description = "점검할 때의 허용 위반 건수입니다. 위반 건수가 이 값보다 크면 FAIL 입니다.", example = "0")
    private int threshold;
    @Schema(description = "판정입니다. PASS 는 통과, FAIL 은 허용 건수 초과입니다.", example = "FAIL", allowableValues = {"PASS", "FAIL"})
    private String result = "";
    @Schema(description = "위반 예시 키를 쉼표로 이은 값이며 최대 10개입니다. 위반이 없으면 비어 있습니다.", example = "title:12, title:15, title:31", nullable = true)
    private String sampleKeys;

    public String getRuleCode() {
        return ruleCode;
    }

    public void setRuleCode(String ruleCode) {
        this.ruleCode = ruleCode;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String ruleName) {
        this.ruleName = ruleName;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public int getViolationCount() {
        return violationCount;
    }

    public void setViolationCount(int violationCount) {
        this.violationCount = violationCount;
    }

    public int getThreshold() {
        return threshold;
    }

    public void setThreshold(int threshold) {
        this.threshold = threshold;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getSampleKeys() {
        return sampleKeys;
    }

    public void setSampleKeys(String sampleKeys) {
        this.sampleKeys = sampleKeys;
    }

}
