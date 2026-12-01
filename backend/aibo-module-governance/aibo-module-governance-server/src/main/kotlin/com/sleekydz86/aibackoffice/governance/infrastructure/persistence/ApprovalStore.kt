package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ApprovalRequest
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

    fun list(status: ApprovalStatus?, requesterId: String?, offset: Int, limit: Int, ascending: Boolean): List<ApprovalRequest> =
        mapper.selectList(status, requesterId, ascending, offset, limit)

    fun count(status: ApprovalStatus?, requesterId: String?): Long = mapper.count(status, requesterId)

    fun decide(id: Long, from: ApprovalStatus, to: ApprovalStatus, approverId: String?, comment: String?, at: LocalDateTime): Boolean =
        mapper.decide(id, from, to, approverId, comment, at) == 1

    fun finish(id: Long, to: ApprovalStatus, resultJson: String): Boolean =
        mapper.finish(id, ApprovalStatus.APPROVED, to, resultJson) == 1

    fun findExpired(now: LocalDateTime, limit: Int): List<Long> =
        mapper.selectExpiredIds(ApprovalStatus.PENDING, now, limit)
}
