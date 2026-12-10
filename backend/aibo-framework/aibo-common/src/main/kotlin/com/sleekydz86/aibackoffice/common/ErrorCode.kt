package com.sleekydz86.aibackoffice.common

import io.swagger.v3.oas.annotations.media.Schema

enum class ErrorCode(val status: Int, val defaultMessage: String) {
    VALIDATION_FAILED(400, "요청 값이 올바르지 않습니다."),
    UNAUTHORIZED(401, "로그인이 필요합니다."),
    BAD_CREDENTIALS(401, "이메일 또는 비밀번호가 맞지 않습니다."),
    PERMISSION_DENIED(403, "이 작업을 할 권한이 없습니다."),
    SCOPE_DENIED(403, "담당하는 채널 밖의 대상입니다."),
    SELF_APPROVAL(403, "자기 요청은 직접 승인할 수 없습니다."),
    APPROVAL_REQUIRED(403, "승인을 거쳐야 실행할 수 있는 작업입니다."),
    TOOL_DISABLED(403, "사용이 꺼진 툴입니다."),
    NOT_FOUND(404, "대상을 찾을 수 없습니다."),
    CONFLICT(409, "다른 변경과 충돌했습니다."),
    INVALID_STATE(409, "지금 상태에서는 할 수 없는 작업입니다."),
    IDEMPOTENCY_MISMATCH(422, "같은 멱등 키로 다른 요청이 왔습니다."),
    ACCOUNT_LOCKED(423, "잠긴 계정입니다. 잠시 뒤 다시 시도하세요."),
    TOO_MANY_REQUESTS(429, "요청이 너무 많습니다. 잠시 뒤 다시 시도하세요."),
    SERVICE_NOT_CONFIGURED(503, "서비스 설정이 끝나지 않았습니다. 환경변수를 확인하세요."),
    SERVICE_CLOSED(503, "지금은 AI 상담 운영 시간이 아닙니다."),
    PENDING_APPROVAL(202, "승인 대기 중입니다."),
    UPSTREAM_FAILED(502, "연동 서비스 호출에 실패했습니다."),
    INTERNAL_ERROR(500, "처리 중 오류가 났습니다."),
}

open class BusinessException(
    val code: ErrorCode,
    message: String = code.defaultMessage,
) : RuntimeException(message)

@Schema(description = "aibo 서비스가 오류를 돌려줄 때 쓰는 공통 본문입니다. HTTP 상태는 code 에 정해진 값을 따릅니다.")
data class ErrorResponse(
    @field:Schema(
        description = "오류 코드입니다. 값과 HTTP 상태와 뜻은 다음과 같습니다. VALIDATION_FAILED 400 요청 값이 올바르지 않음, UNAUTHORIZED 401 로그인 필요, BAD_CREDENTIALS 401 이메일이나 비밀번호가 맞지 않음, PERMISSION_DENIED 403 권한 없음, SCOPE_DENIED 403 담당 채널 밖의 대상, SELF_APPROVAL 403 자기 요청 승인, APPROVAL_REQUIRED 403 승인을 거쳐야 하는 작업, TOOL_DISABLED 403 사용이 꺼진 툴, NOT_FOUND 404 대상 없음, CONFLICT 409 다른 변경과 충돌, INVALID_STATE 409 지금 상태에서 할 수 없는 작업, IDEMPOTENCY_MISMATCH 422 같은 멱등 키로 다른 요청, ACCOUNT_LOCKED 423 잠긴 계정, TOO_MANY_REQUESTS 429 요청이 너무 많음, SERVICE_NOT_CONFIGURED 503 서비스 설정이 끝나지 않음, SERVICE_CLOSED 503 AI 상담 운영 시간이 아님, PENDING_APPROVAL 202 승인 대기, UPSTREAM_FAILED 502 연동 서비스 호출 실패, INTERNAL_ERROR 500 처리 중 오류.",
        example = "VALIDATION_FAILED",
        allowableValues = ["VALIDATION_FAILED", "UNAUTHORIZED", "BAD_CREDENTIALS", "PERMISSION_DENIED", "SCOPE_DENIED", "SELF_APPROVAL", "APPROVAL_REQUIRED", "TOOL_DISABLED", "NOT_FOUND", "CONFLICT", "INVALID_STATE", "IDEMPOTENCY_MISMATCH", "ACCOUNT_LOCKED", "TOO_MANY_REQUESTS", "SERVICE_NOT_CONFIGURED", "SERVICE_CLOSED", "PENDING_APPROVAL", "UPSTREAM_FAILED", "INTERNAL_ERROR"],
    )
    val code: String,
    @field:Schema(description = "사람이 읽는 오류 설명입니다. 쉬운 한국어 문장이고 화면에 그대로 보여 줘도 됩니다.", example = "요청 값이 올바르지 않습니다.")
    val message: String,
    @field:Schema(
        description = "요청 하나를 gateway부터 끝까지 따라가는 추적 번호입니다. 감사 로그 화면에서 이 번호로 같은 흐름을 찾을 수 있습니다. 추적 번호가 없으면 비어 있습니다.",
        example = "6f1c2a9b8d7e4f30",
    )
    val traceId: String?,
)
