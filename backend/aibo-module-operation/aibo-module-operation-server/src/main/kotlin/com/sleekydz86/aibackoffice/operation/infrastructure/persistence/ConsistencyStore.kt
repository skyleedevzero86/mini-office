package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import com.sleekydz86.aibackoffice.operation.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.operation.domain.PublishedHiddenSlot
import java.time.LocalDateTime
import org.springframework.stereotype.Component

data class RecordedFinding(val finding: ConsistencyFinding, val newlyFound: Boolean)

@Component
class ConsistencyStore(private val mapper: ConsistencyMapper) {

    fun publishedHidden(now: LocalDateTime, limit: Int): List<PublishedHiddenSlot> = mapper.selectPublishedHidden(now, limit)

    fun record(checkCode: String, targetKey: String, now: LocalDateTime): RecordedFinding {
        val changed = mapper.upsertFinding(checkCode, targetKey, now)
        val finding = mapper.selectFinding(checkCode, targetKey)
            ?: throw IllegalStateException("저장한 상태 어긋남 기록을 다시 읽지 못했습니다. 점검=$checkCode 대상=$targetKey")
        return RecordedFinding(finding, changed == 1)
    }

    fun attachIssue(findingId: Long, issueId: Long) {
        mapper.updateFindingIssue(findingId, issueId)
    }
}
