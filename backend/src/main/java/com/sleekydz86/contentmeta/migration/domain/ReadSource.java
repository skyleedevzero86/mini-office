package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "작품 읽기 원천입니다. LEGACY 는 구시스템 표를 읽는 상태라서 새 작품 목록 주소가 닫혀 있습니다. NEW 는 새 구조를 읽는 상태입니다")
public enum ReadSource {
    LEGACY,
    NEW
}
