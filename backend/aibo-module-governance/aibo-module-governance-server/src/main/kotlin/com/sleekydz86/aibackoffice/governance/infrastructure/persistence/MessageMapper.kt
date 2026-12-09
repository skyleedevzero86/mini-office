package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.Message
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface MessageMapper {

    fun insert(@Param("row") message: Message, @Param("key") key: GeneratedKey): Int

    fun selectById(@Param("id") id: Long): Message?

    fun selectList(
        @Param("userId") userId: String,
        @Param("inbox") inbox: Boolean,
        @Param("unreadOnly") unreadOnly: Boolean,
        @Param("keyword") keyword: String?,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<Message>

    fun count(
        @Param("userId") userId: String,
        @Param("inbox") inbox: Boolean,
        @Param("unreadOnly") unreadOnly: Boolean,
        @Param("keyword") keyword: String?,
    ): Long

    fun markRead(@Param("id") id: Long, @Param("recipientId") recipientId: String, @Param("at") at: LocalDateTime): Int
}
