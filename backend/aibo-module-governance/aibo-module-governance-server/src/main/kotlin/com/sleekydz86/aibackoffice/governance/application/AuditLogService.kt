package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.file.core.FileRules
import com.sleekydz86.aibackoffice.framework.file.core.FileStorage
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.governance.domain.AuditLog
import com.sleekydz86.aibackoffice.governance.domain.AuditLogFilter
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.AuditLogStore
import io.swagger.v3.oas.annotations.media.Schema
import java.io.ByteArrayInputStream
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.json.JsonMapper

@Schema(description = "감사 기록 한 건입니다. 누가 무엇을 했고 결과가 어땠는지 남깁니다.")
data class AuditLogView(
    @field:Schema(description = "감사 기록 번호입니다.", example = "1024")
    val id: Long,
    @field:Schema(description = "요청을 따라가는 추적 번호입니다. 같은 요청에서 나온 기록은 같은 값을 가집니다.", example = "3f9a1c2b7d4e4f0a9b8c6d5e4f3a2b1c", nullable = true)
    val traceId: String?,
    @field:Schema(description = "행동한 쪽의 종류입니다. HUMAN 은 사람, AGENT 는 에이전트, SYSTEM 은 서버의 자동 작업입니다.", example = "HUMAN")
    val actorType: ActorType,
    @field:Schema(description = "행동한 쪽의 번호입니다. 사람이면 사용자 번호, 자동 작업이면 작업 이름입니다.", example = "7")
    val actorId: String,
    @field:Schema(description = "서비스가 사람 대신 행동했을 때 그 사람의 사용자 번호입니다. 아니면 비어 있습니다.", example = "3", nullable = true)
    val onBehalfOf: String?,
    @field:Schema(description = "기록을 남긴 서비스 이름입니다.", example = "governance")
    val service: String,
    @field:Schema(description = "한 일의 이름입니다.", example = "approval.approve")
    val action: String,
    @field:Schema(description = "대상 종류입니다. 없으면 비어 있습니다.", example = "approval_request", nullable = true)
    val resourceType: String?,
    @field:Schema(description = "대상 번호입니다. 없으면 비어 있습니다.", example = "42", nullable = true)
    val resourceId: String?,
    @field:Schema(description = "바꾸기 전 값입니다. 기록된 JSON 을 그대로 돌려줍니다. 없으면 비어 있습니다.", example = "{\"enabled\":true}", nullable = true)
    val beforeValue: Any?,
    @field:Schema(description = "바꾼 뒤 값이나 실행 결과입니다. 기록된 JSON 을 그대로 돌려줍니다. 없으면 비어 있습니다.", example = "{\"enabled\":false}", nullable = true)
    val afterValue: Any?,
    @field:Schema(description = "결과입니다. SUCCESS 는 성공, DENIED 는 권한이나 규칙 때문에 거절됨, PENDING 은 승인을 기다리는 중, FAILED 는 실패를 뜻합니다.", example = "SUCCESS")
    val result: AuditResult,
    @field:Schema(description = "이유나 실패 내용입니다. 없으면 비어 있습니다.", example = "편성 시간이 겹쳐서 반려합니다.", nullable = true)
    val reason: String?,
    @field:Schema(description = "관련된 승인 요청 번호입니다. 없으면 비어 있습니다.", example = "42", nullable = true)
    val approvalId: Long?,
    @field:Schema(description = "일이 일어난 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T15:10:00+09:00")
    val createdAt: OffsetDateTime,
)

data class AuditLogPage(val items: List<AuditLogView>, val total: Long)

@Schema(description = "자동화를 검토해 볼 만한 작업 한 줄입니다.")
data class AutomationCandidateView(
    @field:Schema(description = "작업 이름입니다. 상태 어긋남이면 consistency. 으로 시작합니다.", example = "schedule.publish")
    val action: String,
    @field:Schema(description = "기간 안에 그 작업이 기록된 건수입니다.", example = "38")
    val count: Long,
    @field:Schema(description = "그 작업을 한 서로 다른 행동 주체 수입니다.", example = "4")
    val actorCount: Long,
    @field:Schema(description = "기간 안에서 그 작업이 마지막으로 기록된 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T14:30:00+09:00")
    val lastAt: OffsetDateTime,
    @field:Schema(description = "검토를 권하는 안내 문장입니다.", example = "최근 7일 동안 4명이 38번 직접 한 작업입니다. 에이전트 툴이나 자동 처리로 바꿀 수 있는지 검토해 보세요.")
    val suggestion: String,
    @field:Schema(
        description = "후보 종류입니다. REPEATED_WORK 는 사람이 직접 되풀이해 성공한 작업, CONSISTENCY 는 매일 점검에서 되풀이해 찾은 상태 어긋남입니다.",
        example = "REPEATED_WORK",
        allowableValues = ["REPEATED_WORK", "CONSISTENCY"],
    )
    val kind: String = KIND_REPEATED_WORK,
) {
    companion object {
        const val KIND_REPEATED_WORK = "REPEATED_WORK"
        const val KIND_CONSISTENCY = "CONSISTENCY"
    }
}

@Schema(description = "감사 기록을 CSV 파일로 내보낸 결과입니다.")
data class AuditExportView(
    @field:Schema(description = "만든 파일 이름입니다. audit-logs-연월일-시분초.csv 형식입니다.", example = "audit-logs-20261202-150000.csv")
    val fileName: String,
    @field:Schema(description = "파일에 담은 기록 수입니다. 최대 10000건입니다.", example = "1250", maximum = "10000")
    val rows: Int,
    @field:Schema(description = "조건에 맞는 기록이 10000건을 넘어 일부만 담았는지 여부입니다.", example = "false")
    val truncated: Boolean,
    @field:Schema(description = "파일을 내려받는 임시 주소입니다. 만료 시각이 지나면 쓸 수 없습니다.", example = "http://localhost:9000/aibo-files/exports/audit/0f1e2d3c-audit-logs-20261202-150000.csv?X-Amz-Signature=********")
    val downloadUrl: String,
    @field:Schema(description = "내려받기 주소가 만료되는 시각입니다. 서울 시간 기준이며 기본은 만든 뒤 10분입니다.", example = "2026-12-02T15:10:00+09:00")
    val expiresAt: OffsetDateTime,
)

@Service
class AuditLogService(
    private val logs: AuditLogStore,
    private val jsonMapper: JsonMapper,
    private val storage: ObjectProvider<FileStorage>,
    private val rules: FileRules,
    private val audit: AuditRecorder,
    private val clock: Clock,
    private val notificationFactory: NotificationFactory,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun ingestPayloads(payloads: List<String>): Int =
        ingest(payloads.mapNotNull { payload ->
            runCatching { jsonMapper.readValue(payload, MAP_TYPE) }
                .onFailure { log.error("읽을 수 없는 감사 기록을 건너뜁니다. 이유={}", it.message) }
                .getOrNull()
        })

    @Transactional
    fun ingest(events: List<Map<String, Any?>>): Int {
        if (events.size > MAX_BATCH) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "감사 기록은 한 번에 ${MAX_BATCH}건까지 받을 수 있습니다.")
        }
        val rows = events.mapNotNull { event ->
            runCatching { toLog(event) }
                .onFailure { log.error("형식이 맞지 않는 감사 기록을 건너뜁니다. 이유={}", it.message) }
                .getOrNull()
        }
        logs.insertAll(rows)
        notificationFactory.fromAuditLogs(rows)
        return rows.size
    }

    @Transactional(readOnly = true)
    fun search(user: LoginUser, filter: AuditLogFilter, query: ListQuery): AuditLogPage {
        SecurityFrameworkUtils.requirePermission(user, Permissions.AUDIT_READ)
        val items = logs.search(filter, query.offset, query.limit, query.ascending).map(::view)
        return AuditLogPage(items, logs.count(filter))
    }

    fun export(user: LoginUser, filter: AuditLogFilter): AuditExportView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.AUDIT_READ)
        val files = storage.ifAvailable ?: throw BusinessException(
            ErrorCode.SERVICE_NOT_CONFIGURED,
            "파일 저장소 설정이 없습니다. 환경변수 FILE_BUCKET 을 확인하세요.",
        )
        val total = logs.count(filter)
        val rows = logs.search(filter, 0, MAX_EXPORT_ROWS, ascending = false)
        val bytes = AuditCsv.write(rows)
        val now = LocalDateTime.now(clock)
        val fileName = "audit-logs-${now.format(FILE_TIME)}.csv"
        val key = rules.key("exports/audit", fileName)
        files.put(key, "text/csv", bytes.size.toLong(), ByteArrayInputStream(bytes))
        val link = files.downloadLink(key, fileName)
        audit.record(
            user,
            action = "audit.export",
            result = AuditResult.SUCCESS,
            resourceType = "audit_export",
            resourceId = key,
            afterValue = mapOf("rows" to rows.size, "filter" to filter.toString()),
        )
        log.info("감사 기록을 내보냈습니다. 건수={} 전체={} 요청자={}", rows.size, total, user.effectiveUserId)
        return AuditExportView(fileName, rows.size, total > rows.size, link.url.toString(), link.expiresAt.atZone(Zones.SEOUL).toOffsetDateTime())
    }

    @Transactional(readOnly = true)
    fun automationCandidates(user: LoginUser, days: Int, limit: Int): List<AutomationCandidateView> {
        SecurityFrameworkUtils.requirePermission(user, Permissions.AUDIT_READ)
        if (days !in 1..MAX_DAYS) throw BusinessException(ErrorCode.VALIDATION_FAILED, "기간은 1일부터 ${MAX_DAYS}일까지 고를 수 있습니다.")
        if (limit !in 1..MAX_CANDIDATES) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "개수는 1부터 ${MAX_CANDIDATES}까지 고를 수 있습니다.")
        }
        val since = LocalDateTime.now(clock).minusDays(days.toLong())
        val repeated = logs.humanActions(since, limit).map {
            AutomationCandidateView(
                action = it.action,
                count = it.count,
                actorCount = it.actorCount,
                lastAt = SeoulTime.toOffset(it.lastAt),
                suggestion = "최근 ${days}일 동안 ${it.actorCount}명이 ${it.count}번 직접 한 작업입니다. 에이전트 툴이나 자동 처리로 바꿀 수 있는지 검토해 보세요.",
            )
        }
        val consistency = logs.consistencyActions(since, limit).map {
            AutomationCandidateView(
                action = it.action,
                count = it.count,
                actorCount = it.actorCount,
                lastAt = SeoulTime.toOffset(it.lastAt),
                suggestion = "최근 ${days}일 동안 같은 종류의 상태 어긋남을 ${it.count}건 찾았습니다. 되풀이된다면 원인을 고치거나 자동으로 바로잡는 처리를 검토해 보세요.",
                kind = AutomationCandidateView.KIND_CONSISTENCY,
            )
        }
        return repeated + consistency
    }

    private fun toLog(event: Map<String, Any?>): AuditLog {
        fun text(name: String, max: Int): String? = event[name]?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.take(max)
        fun required(name: String, max: Int): String = text(name, max) ?: throw IllegalArgumentException("$name 값이 없습니다.")
        val occurredAt = text("occurredAt", 64)?.let { OffsetDateTime.parse(it).atZoneSameInstant(Zones.SEOUL).toLocalDateTime() }
            ?: LocalDateTime.now(clock)
        return AuditLog(
            id = null,
            traceId = text("traceId", 64),
            actorType = ActorType.valueOf(required("actorType", 10)),
            actorId = required("actorId", 100),
            onBehalfOf = text("onBehalfOf", 100),
            service = required("service", 30),
            action = required("action", 100),
            resourceType = text("resourceType", 50),
            resourceId = text("resourceId", 100),
            beforeJson = event["beforeValue"]?.let(jsonMapper::writeValueAsString),
            afterJson = event["afterValue"]?.let(jsonMapper::writeValueAsString),
            result = AuditResult.valueOf(required("result", 10)),
            reason = text("reason", 500),
            approvalId = (event["approvalId"] as? Number)?.toLong(),
            createdAt = occurredAt,
        )
    }

    private fun view(log: AuditLog): AuditLogView = AuditLogView(
        id = log.id ?: 0,
        traceId = log.traceId,
        actorType = log.actorType,
        actorId = log.actorId,
        onBehalfOf = log.onBehalfOf,
        service = log.service,
        action = log.action,
        resourceType = log.resourceType,
        resourceId = log.resourceId,
        beforeValue = log.beforeJson?.let { jsonMapper.readValue(it, Any::class.java) },
        afterValue = log.afterJson?.let { jsonMapper.readValue(it, Any::class.java) },
        result = log.result,
        reason = log.reason,
        approvalId = log.approvalId,
        createdAt = SeoulTime.toOffset(log.createdAt),
    )

    companion object {
        private val MAP_TYPE = object : TypeReference<Map<String, Any?>>() {}
        private val FILE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        private const val MAX_BATCH = 500
        private const val MAX_EXPORT_ROWS = 10_000
        private const val MAX_DAYS = 30
        private const val MAX_CANDIDATES = 50
    }
}

object AuditCsv {

    private val HEADER = listOf(
        "id", "created_at", "trace_id", "actor_type", "actor_id", "on_behalf_of", "service", "action",
        "resource_type", "resource_id", "result", "reason", "approval_id", "before_value", "after_value",
    )
    private val BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private val FORMULA_START = setOf('=', '+', '-', '@', '\t', '\r')

    fun write(rows: List<AuditLog>): ByteArray {
        val text = buildString {
            appendLine(HEADER.joinToString(","))
            rows.forEach { row ->
                val cells = listOf(
                    row.id?.toString(), SeoulTime.toOffset(row.createdAt).toString(), row.traceId, row.actorType.name, row.actorId,
                    row.onBehalfOf, row.service, row.action, row.resourceType, row.resourceId, row.result.name, row.reason,
                    row.approvalId?.toString(), row.beforeJson, row.afterJson,
                )
                appendLine(cells.joinToString(",") { cell(it) })
            }
        }
        return BOM + text.toByteArray(Charsets.UTF_8)
    }

    fun cell(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        val guarded = if (value.first() in FORMULA_START) "'$value" else value
        val needsQuote = guarded.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + guarded.replace("\"", "\"\"") + "\"" else guarded
    }
}
