package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.governance.domain.InconsistentApproval
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ConsistencyMapper {

    fun selectStuckApprovals(@Param("before") before: LocalDateTime, @Param("limit") limit: Int): List<InconsistentApproval>

    fun selectUnnotifiedExpired(
        @Param("before") before: LocalDateTime,
        @Param("kind") kind: String,
        @Param("resourceType") resourceType: String,
        @Param("limit") limit: Int,
    ): List<InconsistentApproval>

    fun upsertFinding(
        @Param("checkCode") checkCode: String,
        @Param("targetKey") targetKey: String,
        @Param("now") now: LocalDateTime,
    ): Int

    fun selectFinding(@Param("checkCode") checkCode: String, @Param("targetKey") targetKey: String): ConsistencyFinding?

    fun updateFindingIssue(@Param("id") id: Long, @Param("issueId") issueId: Long): Int
}
