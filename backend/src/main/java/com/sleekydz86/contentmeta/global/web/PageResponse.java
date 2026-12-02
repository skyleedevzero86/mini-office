package com.sleekydz86.contentmeta.global.web;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "쪽 단위로 나눈 목록 응답입니다.")
public record PageResponse<T>(
        @ArraySchema(arraySchema = @Schema(description = "이번 쪽의 항목입니다. 항목 형식은 주소마다 다릅니다."))
        List<T> items,
        @Schema(description = "이번 쪽 번호입니다. 각 주소가 받은 쪽 번호를 그대로 돌려줍니다.", example = "0")
        int page,
        @Schema(description = "한 쪽 크기입니다.", example = "20")
        int size,
        @Schema(description = "조건에 맞는 전체 항목 수입니다.", example = "153")
        long total,
        @Schema(description = "전체 쪽 수입니다. 전체 항목이 0이면 0입니다.", example = "8")
        int totalPages
) {

    public static <T> PageResponse<T> of(List<T> items, int page, int size, long total) {
        int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
        return new PageResponse<>(items, page, size, total, totalPages);
    }
}
