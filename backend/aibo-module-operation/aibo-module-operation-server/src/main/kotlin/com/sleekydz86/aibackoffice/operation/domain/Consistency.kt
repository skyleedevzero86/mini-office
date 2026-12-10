package com.sleekydz86.aibackoffice.operation.domain

import java.time.LocalDateTime

enum class ConsistencyCheck(val action: String) {
    PUBLISHED_HIDDEN("consistency.published_hidden"),
}

data class ConsistencyFinding(
    val id: Long,
    val checkCode: String,
    val targetKey: String,
    val issueId: Long?,
    val foundCount: Int,
)

data class PublishedHiddenSlot(
    val slotId: Long,
    val channelCode: String,
    val contentId: Long,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val reason: String?,
)
