package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ApprovalDailyCount
import com.sleekydz86.aibackoffice.governance.domain.ApprovalRequest
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatusCount
import com.sleekydz86.aibackoffice.governance.domain.ApprovalStatus
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class ApprovalStore(private val mapper: ApprovalMapper) {

    fun insert(request: ApprovalRequest): Long {
        val key = GeneratedKey()
        mapper.insert(request, key)
        return key.id ?: throw IllegalStateException("승인 요청 번호를 받지 못했습니다.")
    }

    fun find(id: Long): ApprovalRequest? = mapper.selectById(id)

    fun findByIdempotencyKey(key: String): ApprovalRequest? = mapper.selectByIdempotencyKey(key)

    fun list(status: ApprovalStatus?, requesterId: String?, offset: Int, limit: Int, ascending: Boolean, keyword: String? = null): List<ApprovalRequest> =
        mapper.selectList(status, requesterId, keyword, ascending, offset, limit)

    fun count(status: ApprovalStatus?, requesterId: String?, keyword: String? = null): Long = mapper.count(status, requesterId, keyword)

    fun countByStatus(requesterId: String?): List<ApprovalStatusCount> = mapper.countByStatus(requesterId)

    fun dailyCounts(requesterId: String?, from: LocalDateTime): List<ApprovalDailyCount> = mapper.dailyCounts(requesterId, from)

    fun decide(id: Long, from: ApprovalStatus, to: ApprovalStatus, approverId: String?, comment: String?, at: LocalDateTime): Boolean =
        mapper.decide(id, from, to, approverId, comment, at) == 1

    fun finish(id: Long, to: ApprovalStatus, resultJson: String): Boolean =
        mapper.finish(id, ApprovalStatus.APPROVED, to, resultJson) == 1

    fun findExpired(now: LocalDateTime, limit: Int): List<Long> =
        mapper.selectExpiredIds(ApprovalStatus.PENDING, now, limit)
}
