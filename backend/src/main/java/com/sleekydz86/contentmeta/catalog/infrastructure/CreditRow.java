package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "작품의 출연자나 제작진 한 명입니다.")
public class CreditRow {

    @Schema(description = "인물 ID입니다.", example = "100")
    private long personId;
    @Schema(description = "인물 표시 이름입니다.", example = "윤계상")
    private String personName = "";
    @Schema(description = "역할입니다. CAST는 출연, DIRECTOR는 감독, WRITER는 각본, CREATOR는 원작과 기획입니다.", example = "CAST", allowableValues = {"CAST", "DIRECTOR", "WRITER", "CREATOR"})
    private String roleType = "";
    @Schema(description = "배역 이름입니다. 없으면 빈 문자열입니다.", example = "강이안")
    private String characterName = "";
    @Schema(description = "같은 역할 안에서의 표시 순서입니다. 작을수록 앞에 나옵니다.", example = "0")
    private int creditOrder;
    @Schema(description = "이름만으로 만든 인물이면 true입니다. true이면 동명이인인지 확인이 필요하고, 외부 ID가 붙어 확인되면 false입니다.", example = "true")
    private boolean nameOnly = true;

    public long getPersonId() {
        return personId;
    }

    public void setPersonId(long personId) {
        this.personId = personId;
    }

    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }

    public String getRoleType() {
        return roleType;
    }

    public void setRoleType(String roleType) {
        this.roleType = roleType;
    }

    public String getCharacterName() {
        return characterName;
    }

    public void setCharacterName(String characterName) {
        this.characterName = characterName;
    }

    public int getCreditOrder() {
        return creditOrder;
    }

    public void setCreditOrder(int creditOrder) {
        this.creditOrder = creditOrder;
    }

    public boolean isNameOnly() {
        return nameOnly;
    }

    public void setNameOnly(boolean nameOnly) {
        this.nameOnly = nameOnly;
    }

}
