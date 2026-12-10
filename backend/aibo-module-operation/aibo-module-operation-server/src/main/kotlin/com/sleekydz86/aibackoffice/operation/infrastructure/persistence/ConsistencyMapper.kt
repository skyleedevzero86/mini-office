package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import com.sleekydz86.aibackoffice.operation.domain.ConsistencyFinding
import com.sleekydz86.aibackoffice.operation.domain.PublishedHiddenSlot
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ConsistencyMapper {

    fun selectPublishedHidden(@Param("now") now: LocalDateTime, @Param("limit") limit: Int): List<PublishedHiddenSlot>

    fun upsertFinding(
        @Param("checkCode") checkCode: String,
        @Param("targetKey") targetKey: String,
        @Param("now") now: LocalDateTime,
    ): Int

    fun selectFinding(@Param("checkCode") checkCode: String, @Param("targetKey") targetKey: String): ConsistencyFinding?

    fun updateFindingIssue(@Param("id") id: Long, @Param("issueId") issueId: Long): Int
}
