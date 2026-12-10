package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.governance.domain.InconsistentApproval
import com.sleekydz86.aibackoffice.governance.domain.NotificationKind
import java.time.LocalDateTime
import org.springframework.stereotype.Component

data class RecordedFinding(val finding: ConsistencyFinding, val newlyFound: Boolean)

@Component
class ConsistencyStore(private val mapper: ConsistencyMapper) {

    fun stuckApprovals(before: LocalDateTime, limit: Int): List<InconsistentApproval> = mapper.selectStuckApprovals(before, limit)

    fun unnotifiedExpired(before: LocalDateTime, limit: Int): List<InconsistentApproval> =
        mapper.selectUnnotifiedExpired(before, NotificationKind.APPROVAL_EXPIRED.name, APPROVAL_RESOURCE, limit)

    fun record(checkCode: String, targetKey: String, now: LocalDateTime): RecordedFinding {
        val changed = mapper.upsertFinding(checkCode, targetKey, now)
        val finding = mapper.selectFinding(checkCode, targetKey)
            ?: throw IllegalStateException("저장한 상태 어긋남 기록을 다시 읽지 못했습니다. 점검=$checkCode 대상=$targetKey")
        return RecordedFinding(finding, changed == 1)
    }

    fun attachIssue(findingId: Long, issueId: Long) {
        mapper.updateFindingIssue(findingId, issueId)
    }

    companion object {
        private const val APPROVAL_RESOURCE = "approval"
    }
}
