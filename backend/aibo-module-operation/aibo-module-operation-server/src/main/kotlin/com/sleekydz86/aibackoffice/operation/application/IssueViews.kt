package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.operation.domain.CommentSource
import com.sleekydz86.aibackoffice.operation.domain.ContentExposure
import com.sleekydz86.aibackoffice.operation.domain.Issue
import com.sleekydz86.aibackoffice.operation.domain.IssueComment
import com.sleekydz86.aibackoffice.operation.domain.IssueStatus
import com.sleekydz86.aibackoffice.operation.domain.IssueType
import com.sleekydz86.aibackoffice.operation.domain.Severity
import io.swagger.v3.oas.annotations.media.Schema
import java.time.OffsetDateTime

@Schema(description = "운영 이슈 한 건입니다.")
data class IssueView(
    @field:Schema(description = "이슈 번호입니다.", example = "1")
    val id: Long,
    @field:Schema(description = "이슈 유형입니다. PLAYBACK_ERROR 는 재생 오류, META_ERROR 는 메타데이터 오류, RIGHTS 는 방영 권리 문제, CONSISTENCY 는 서비스끼리 상태가 어긋난 문제입니다.", example = "PLAYBACK_ERROR")
    val type: IssueType,
    @field:Schema(description = "심각도입니다. LOW 는 낮음, MEDIUM 은 보통, HIGH 는 높음, CRITICAL 은 매우 심각입니다.", example = "CRITICAL")
    val severity: Severity,
    @field:Schema(description = "이슈 상태입니다. OPEN 은 접수, ASSIGNED 는 담당자 배정, RESOLVED 는 해결입니다. OPEN 에서 담당자를 배정하면 ASSIGNED, ASSIGNED 에서 해결하면 RESOLVED 가 됩니다.", example = "OPEN")
    val status: IssueStatus,
    @field:Schema(description = "이슈가 걸린 작품 번호입니다. 특정 작품과 관계없는 이슈면 비어 있습니다.", example = "1")
    val contentId: Long?,
    @field:Schema(
        description = "이슈를 맡은 채널 코드입니다. 채널이 적힌 이슈는 그 채널을 맡은 사람만 보고 고칠 수 있습니다. 비어 있으면 모든 채널에 걸친 공통 이슈라서 이슈 읽기 권한이 있는 사람 모두가 봅니다.",
        example = "TVN",
    )
    val channelCode: String?,
    @field:Schema(description = "이슈 제목입니다.", example = "유체이탈자 1화 재생이 중간에 멈춤")
    val title: String,
    @field:Schema(description = "이슈 본문입니다.", example = "앱에서 1화를 재생하면 12분쯤에서 멈춘다는 문의가 여러 건 들어왔습니다.")
    val description: String,
    @field:Schema(description = "이슈를 등록한 사용자 번호입니다. 하루 한 번 상태 어긋남 점검이 등록한 이슈면 consistency-check, 다른 서비스가 등록한 이슈면 그 서비스 아이디가 들어갑니다.", example = "2")
    val reporter: String,
    @field:Schema(description = "배정된 담당자 번호입니다. 아직 배정 전이면 비어 있습니다.", example = "4")
    val assigneeId: Long?,
    @field:Schema(description = "해결 내용입니다. 해결 전이면 비어 있습니다.", example = "재생 서버 설정을 고쳐 정상 재생을 확인했습니다.")
    val resolution: String?,
    @field:Schema(description = "이슈를 등록한 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
    @field:Schema(description = "이슈를 해결한 시각입니다. 서울 시간대로 돌려주고, 해결 전이면 비어 있습니다.", example = "2026-12-02T18:30:00+09:00")
    val resolvedAt: OffsetDateTime?,
) {
    companion object {
        fun from(issue: Issue): IssueView = IssueView(
            id = issue.requireId(),
            type = issue.type,
            severity = issue.severity,
            status = issue.status,
            contentId = issue.contentId,
            channelCode = issue.channelCode,
            title = issue.title,
            description = issue.description,
            reporter = issue.reporter,
            assigneeId = issue.assigneeId,
            resolution = issue.resolution,
            createdAt = SeoulTime.toOffset(issue.createdAt),
            resolvedAt = issue.resolvedAt?.let(SeoulTime::toOffset),
        )
    }
}

@Schema(description = "이슈에 단 댓글 한 개입니다.")
data class CommentView(
    @field:Schema(description = "댓글 번호입니다.", example = "10")
    val id: Long,
    @field:Schema(description = "댓글을 쓴 사용자 번호입니다. 에이전트가 사용자를 대신해 썼으면 그 사용자 번호입니다.", example = "4")
    val author: String,
    @field:Schema(
        description = "누가 쓴 댓글인지 나타냅니다. HUMAN 은 사람이 쓴 댓글이고, AGENT 는 에이전트가 사용자를 대신해 쓴 댓글입니다.",
        example = "HUMAN",
    )
    val source: CommentSource,
    @field:Schema(description = "댓글 내용입니다.", example = "재생 서버 기록을 확인하고 있습니다.")
    val body: String,
    @field:Schema(description = "댓글을 단 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-02T16:10:00+09:00")
    val createdAt: OffsetDateTime,
) {
    companion object {
        fun from(comment: IssueComment): CommentView = CommentView(
            id = comment.requireId(),
            author = comment.author,
            source = comment.source,
            body = comment.body,
            createdAt = SeoulTime.toOffset(comment.createdAt),
        )
    }
}

@Schema(description = "운영 이슈 한 건과 그 이슈의 댓글 전체입니다.")
data class IssueDetailView(
    @field:Schema(description = "이슈 번호입니다.", example = "1")
    val id: Long,
    @field:Schema(description = "이슈 유형입니다. PLAYBACK_ERROR 는 재생 오류, META_ERROR 는 메타데이터 오류, RIGHTS 는 방영 권리 문제, CONSISTENCY 는 서비스끼리 상태가 어긋난 문제입니다.", example = "PLAYBACK_ERROR")
    val type: IssueType,
    @field:Schema(description = "심각도입니다. LOW 는 낮음, MEDIUM 은 보통, HIGH 는 높음, CRITICAL 은 매우 심각입니다.", example = "CRITICAL")
    val severity: Severity,
    @field:Schema(description = "이슈 상태입니다. OPEN 은 접수, ASSIGNED 는 담당자 배정, RESOLVED 는 해결입니다. OPEN 에서 담당자를 배정하면 ASSIGNED, ASSIGNED 에서 해결하면 RESOLVED 가 됩니다.", example = "OPEN")
    val status: IssueStatus,
    @field:Schema(description = "이슈가 걸린 작품 번호입니다. 특정 작품과 관계없는 이슈면 비어 있습니다.", example = "1")
    val contentId: Long?,
    @field:Schema(
        description = "이슈를 맡은 채널 코드입니다. 채널이 적힌 이슈는 그 채널을 맡은 사람만 보고 고칠 수 있습니다. 비어 있으면 모든 채널에 걸친 공통 이슈라서 이슈 읽기 권한이 있는 사람 모두가 봅니다.",
        example = "TVN",
    )
    val channelCode: String?,
    @field:Schema(description = "이슈 제목입니다.", example = "유체이탈자 1화 재생이 중간에 멈춤")
    val title: String,
    @field:Schema(description = "이슈 본문입니다.", example = "앱에서 1화를 재생하면 12분쯤에서 멈춘다는 문의가 여러 건 들어왔습니다.")
    val description: String,
    @field:Schema(description = "이슈를 등록한 사용자 번호입니다. 하루 한 번 상태 어긋남 점검이 등록한 이슈면 consistency-check, 다른 서비스가 등록한 이슈면 그 서비스 아이디가 들어갑니다.", example = "2")
    val reporter: String,
    @field:Schema(description = "배정된 담당자 번호입니다. 아직 배정 전이면 비어 있습니다.", example = "4")
    val assigneeId: Long?,
    @field:Schema(description = "해결 내용입니다. 해결 전이면 비어 있습니다.", example = "재생 서버 설정을 고쳐 정상 재생을 확인했습니다.")
    val resolution: String?,
    @field:Schema(description = "이슈를 등록한 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
    @field:Schema(description = "이슈를 해결한 시각입니다. 서울 시간대로 돌려주고, 해결 전이면 비어 있습니다.", example = "2026-12-02T18:30:00+09:00")
    val resolvedAt: OffsetDateTime?,
    @field:Schema(description = "이슈에 단 댓글 목록입니다. 먼저 쓴 순서로 줍니다. 댓글이 없으면 빈 목록입니다.")
    val comments: List<CommentView>,
) {
    companion object {
        fun from(issue: IssueView, comments: List<CommentView>): IssueDetailView = IssueDetailView(
            id = issue.id,
            type = issue.type,
            severity = issue.severity,
            status = issue.status,
            contentId = issue.contentId,
            channelCode = issue.channelCode,
            title = issue.title,
            description = issue.description,
            reporter = issue.reporter,
            assigneeId = issue.assigneeId,
            resolution = issue.resolution,
            createdAt = issue.createdAt,
            resolvedAt = issue.resolvedAt,
            comments = comments,
        )
    }
}

@Schema(description = "작품 한 건의 노출 상태입니다.")
data class ExposureView(
    @field:Schema(description = "작품 번호입니다.", example = "1")
    val contentId: Long,
    @field:Schema(description = "서비스에 보이는지 여부입니다. true 면 보이고 false 면 숨긴 상태입니다. 한 번도 바뀌지 않은 작품은 true 입니다.", example = "false")
    val exposed: Boolean,
    @field:Schema(description = "마지막으로 노출 상태를 바꾼 이유입니다. 한 번도 바뀌지 않았으면 비어 있습니다.", example = "재생 오류가 고쳐질 때까지 숨깁니다.")
    val reason: String?,
    @field:Schema(description = "숨기게 된 원인 이슈 번호입니다. 숨김을 풀어도 그대로 남습니다. 숨긴 적이 없으면 비어 있습니다.", example = "1")
    val issueId: Long?,
    @field:Schema(description = "마지막 변경을 허락한 승인 번호입니다. 한 번도 바뀌지 않았으면 비어 있습니다.", example = "42")
    val approvalId: Long?,
    @field:Schema(description = "마지막으로 노출 상태를 바꾼 사용자 번호입니다. 한 번도 바뀌지 않았으면 비어 있습니다.", example = "2")
    val updatedBy: String?,
    @field:Schema(description = "마지막으로 노출 상태를 바꾼 시각입니다. 서울 시간대로 돌려주고, 한 번도 바뀌지 않았으면 비어 있습니다.", example = "2026-12-02T15:00:00+09:00")
    val updatedAt: OffsetDateTime?,
) {
    companion object {
        fun from(exposure: ContentExposure): ExposureView = ExposureView(
            contentId = exposure.contentId,
            exposed = exposure.exposed,
            reason = exposure.reason,
            issueId = exposure.issueId,
            approvalId = exposure.approvalId,
            updatedBy = exposure.updatedBy,
            updatedAt = exposure.updatedAt?.let(SeoulTime::toOffset),
        )
    }
}

@Schema(description = "운영 첫 화면에 보여 줄 요약 숫자입니다.")
data class SummaryView(
    @field:Schema(description = "내 담당 채널에서 오늘 서울 날짜에 시작하는 취소되지 않은 편성 수입니다. schedule:read 권한이나 담당 채널이 없으면 0 입니다.", example = "3")
    val todaySlots: Long,
    @field:Schema(description = "내 담당 채널의 초안 편성 수입니다. schedule:read 권한이나 담당 채널이 없으면 0 입니다.", example = "2")
    val draftSlots: Long,
    @field:Schema(
        description = "해결되지 않은 이슈 수를 심각도별로 센 값입니다. 키는 LOW, MEDIUM, HIGH, CRITICAL 네 개가 늘 모두 들어가고, issue:read 권한이 없으면 모두 0 입니다.",
        example = "{\"LOW\": 1, \"MEDIUM\": 1, \"HIGH\": 1, \"CRITICAL\": 1}",
    )
    val openIssuesBySeverity: Map<Severity, Long>,
    @field:Schema(description = "숨긴 작품 수입니다. issue:read 권한이 없으면 0 입니다.", example = "1")
    val hiddenContents: Long,
)

@Schema(description = "운영 이슈를 등록할 때 보내는 본문입니다.")
data class IssueCreateCommand(
    @field:Schema(
        description = "이슈 유형입니다. PLAYBACK_ERROR 는 재생 오류, META_ERROR 는 메타데이터 오류, RIGHTS 는 방영 권리 문제, CONSISTENCY 는 서비스끼리 상태가 어긋난 문제입니다. 대소문자를 가리지 않습니다.",
        example = "PLAYBACK_ERROR",
        allowableValues = ["PLAYBACK_ERROR", "META_ERROR", "RIGHTS", "CONSISTENCY"],
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val type: String? = null,
    @field:Schema(
        description = "심각도입니다. LOW 는 낮음, MEDIUM 은 보통, HIGH 는 높음, CRITICAL 은 매우 심각입니다. 대소문자를 가리지 않습니다.",
        example = "CRITICAL",
        allowableValues = ["LOW", "MEDIUM", "HIGH", "CRITICAL"],
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val severity: String? = null,
    @field:Schema(description = "이슈가 걸린 작품 번호입니다. 주면 1 이상이어야 하고, 특정 작품과 관계없으면 비웁니다.", example = "1")
    val contentId: Long? = null,
    @field:Schema(
        description = "이슈 제목입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 200자를 넘을 수 없습니다.",
        example = "유체이탈자 1화 재생이 중간에 멈춤",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val title: String? = null,
    @field:Schema(
        description = "이슈 본문입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "앱에서 1화를 재생하면 12분쯤에서 멈춘다는 문의가 여러 건 들어왔습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val description: String? = null,
    @field:Schema(
        description = "이슈를 맡을 채널 코드입니다. 대소문자를 가리지 않고 앞뒤 공백을 지웁니다. 주면 내가 맡은 채널이어야 하고, 비우면 모든 채널이 보는 공통 이슈가 됩니다.",
        example = "TVN",
    )
    val channelCode: String? = null,
)

data class SystemIssueCommand(
    val type: IssueType,
    val severity: Severity,
    val contentId: Long?,
    val title: String,
    val description: String,
    val channelCode: String? = null,
)

@Schema(description = "이슈 담당자를 배정할 때 보내는 본문입니다.")
data class IssueAssignCommand(
    @field:Schema(description = "배정할 담당자 사용자 번호입니다. 1 이상이어야 합니다.", example = "4", requiredMode = Schema.RequiredMode.REQUIRED)
    val assigneeId: Long? = null,
)

@Schema(description = "이슈에 댓글을 달 때 보내는 본문입니다.")
data class IssueCommentCommand(
    @field:Schema(
        description = "댓글 내용입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "재생 서버 기록을 확인하고 있습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val body: String? = null,
)

@Schema(description = "이슈를 해결할 때 보내는 본문입니다.")
data class IssueResolveCommand(
    @field:Schema(
        description = "해결 내용입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 10000자를 넘을 수 없습니다.",
        example = "재생 서버 설정을 고쳐 정상 재생을 확인했습니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val resolution: String? = null,
)

@Schema(description = "작품을 숨길 때 보내는 본문입니다.")
data class ExposureHideCommand(
    @field:Schema(description = "숨기게 된 원인 이슈 번호입니다. 1 이상이어야 하고 실제로 있는 이슈여야 합니다.", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    val issueId: Long? = null,
    @field:Schema(
        description = "숨기는 이유입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 500자를 넘을 수 없습니다.",
        example = "재생 오류가 고쳐질 때까지 숨깁니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val reason: String? = null,
)

@Schema(description = "작품 숨김을 풀 때 보내는 본문입니다.")
data class ExposureRestoreCommand(
    @field:Schema(
        description = "숨김을 푸는 이유입니다. 앞뒤 공백을 지운 뒤 비어 있으면 안 되고 500자를 넘을 수 없습니다.",
        example = "재생 오류를 고쳐 다시 보여 줍니다.",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val reason: String? = null,
)

data class IssueFilter(
    val type: IssueType? = null,
    val severity: Severity? = null,
    val status: IssueStatus? = null,
    val contentId: Long? = null,
    val keyword: String? = null,
    val channelCode: String? = null,
)

data class ListPage<T>(val items: List<T>, val total: Long)
